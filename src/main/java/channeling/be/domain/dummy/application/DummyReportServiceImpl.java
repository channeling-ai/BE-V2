package channeling.be.domain.dummy.application;

import channeling.be.domain.dummy.infrastructure.DummyReportCache;
import channeling.be.domain.dummy.infrastructure.DummyReportLlmClient;
import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.DummyReportHandler;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * 체험용 더미 리포트 오케스트레이션 — read-through 조회 → 전용 스레드풀에서 생성 → 캐시 저장.
 */
@Service
@Slf4j
public class DummyReportServiceImpl implements DummyReportService {

    private final RecommendReportRepository recommendReportRepository;
    private final DummyReportCache dummyReportCache;
    private final DummyReportLock dummyReportLock;
    private final DummyReportRateLimiter rateLimiter;
    private final DummyReportBudget budget;
    private final DummyReportLlmClient llmClient;
    private final ThreadPoolTaskExecutor dummyReportExecutor;
    private final ObjectMapper objectMapper;

    /** HTTP read 타임아웃(FastAPI 호출) 밖에서 막히는 경우까지 덮기 위한 대기 상한. */
    @Value("${dummy-report.llm.read-timeout-seconds:300}")
    private long readTimeoutSeconds;
    @Value("${dummy-report.generation-timeout-margin-seconds:30}")
    private long timeoutMarginSeconds;

    // 전용 풀을 이름이 아니라 @Qualifier로 명시해 주입한다 (@RequiredArgsConstructor는 @Qualifier를 생성자로 옮기지 않음).
    public DummyReportServiceImpl(RecommendReportRepository recommendReportRepository,
                                  DummyReportCache dummyReportCache,
                                  DummyReportLock dummyReportLock,
                                  DummyReportRateLimiter rateLimiter,
                                  DummyReportBudget budget,
                                  DummyReportLlmClient llmClient,
                                  @Qualifier("dummyReportExecutor") ThreadPoolTaskExecutor dummyReportExecutor,
                                  ObjectMapper objectMapper) {
        this.recommendReportRepository = recommendReportRepository;
        this.dummyReportCache = dummyReportCache;
        this.dummyReportLock = dummyReportLock;
        this.rateLimiter = rateLimiter;
        this.budget = budget;
        this.llmClient = llmClient;
        this.dummyReportExecutor = dummyReportExecutor;
        this.objectMapper = objectMapper;
    }

    @Override
    public DummyReportResDTO.Result generate(String url, String clientIp) {
        String youtubeVideoId = YoutubeUrlParser.extractVideoId(url);
        if (youtubeVideoId == null) {
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_INVALID_URL);
        }

        // 0) IP 제한 — 히트든 생성이든 모든 요청을 센다 (읽기 폭주까지 막는다)
        if (!rateLimiter.tryConsume(clientIp)) {
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_RATE_LIMITED);
        }

        // 1) 추천 리포트에 이미 완성본이 있으면 그대로 (LLM 0회, 최고 품질)
        Optional<DummyReportResDTO.Result> fromRecommend = findCompletedRecommendReport(youtubeVideoId);
        if (fromRecommend.isPresent()) {
            return fromRecommend.get();
        }

        // 2) 더미 캐시 적중 (LLM 0회)
        Optional<DummyReportResDTO.Result> cached = dummyReportCache.get(youtubeVideoId);
        if (cached.isPresent()) {
            return cached.get().withSource(DummyReportResDTO.Source.CACHE);
        }

        // 3) 일일 예산 게이트 — 비용이 드는 경로 직전에서만 막는다.
        //    앞의 히트 경로는 비용이 0이므로 예산이 소진된 날에도 계속 응답한다.
        if (budget.isExhausted()) {
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_BUDGET_EXHAUSTED);
        }

        // 4) 생성 배타 락 — 같은 영상을 동시에 여러 번 생성하지 않는다.
        //    캐시 조회 이후에만 잡으므로 히트 경로에는 Redis 왕복이 늘지 않는다.
        String lockToken = dummyReportLock.acquire(youtubeVideoId)
                .orElseThrow(() -> {
                    log.info("더미 리포트 생성 중복 요청 거절 - videoId: {}", youtubeVideoId);
                    return new DummyReportHandler(ErrorStatus._DUMMY_REPORT_ALREADY_GENERATING);
                });
        try {
            // 5) 전용 스레드풀에서 생성 — 큐가 차 있으면 즉시 429
            DummyReportLlmClient.GenerationOutcome outcome = generateInIsolatedPool(youtubeVideoId);

            // 성공한 생성의 실제 비용만 누적한다 (실패는 여기까지 오지 않는다)
            budget.add(outcome.costUsd());

            // 실패는 여기까지 오지 않는다 → 실패 결과는 캐시되지 않는다
            // 캐시를 채운 뒤에 락이 풀려야 한다 (finally). 순서가 반대면 그 틈에 들어온 요청이 다시 생성한다.
            dummyReportCache.put(youtubeVideoId, outcome.result());
            return outcome.result();
        } finally {
            dummyReportLock.release(youtubeVideoId, lockToken);
        }
    }

    /**
     * 추천 리포트 테이블의 COMPLETED 행을 응답 shape으로 변환한다.
     * 저장된 blob이 이미 FastAPI가 만든 것과 동일한 구조라 그대로 통과시킨다.
     */
    private Optional<DummyReportResDTO.Result> findCompletedRecommendReport(String youtubeVideoId) {
        return recommendReportRepository.findWithVideoByYoutubeVideoId(youtubeVideoId)
                .filter(report -> report.getStatus() == RecommendReportStatus.COMPLETED)
                .map(report -> toResult(youtubeVideoId, report));
    }

    private DummyReportResDTO.Result toResult(String youtubeVideoId, RecommendReport report) {
        return new DummyReportResDTO.Result(
                youtubeVideoId,
                DummyReportResDTO.Source.RECOMMEND,
                toVideoInfo(report),
                readTree(report.getSummaryJson()),
                readTree(report.getCommentJson()),
                readTree(report.getMetricsJson()),
                readTree(report.getOptimizationJson()),
                readTree(report.getOverviewSummaryJson())
        );
    }

    /**
     * 추천 경로는 FastAPI를 타지 않으므로 영상 메타를 풀에서 채운다.
     * PoolVideo에는 롱폼/숏폼 구분이 없어 videoType은 null로 내려간다.
     * poolVideo는 풀 갱신으로 영상이 빠지면 null이 될 수 있다.
     */
    private DummyReportResDTO.VideoInfo toVideoInfo(RecommendReport report) {
        PoolVideo poolVideo = report.getPoolVideo();
        if (poolVideo == null) {
            return null;
        }
        return new DummyReportResDTO.VideoInfo(
                poolVideo.getTitle(),
                poolVideo.getThumbnail(),
                null,
                poolVideo.getPublishedAt(),
                poolVideo.getChannelPool() != null ? poolVideo.getChannelPool().getChannelTitle() : null,
                report.getGeneratedAt()
        );
    }

    private JsonNode readTree(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            log.warn("추천 리포트 blob 파싱 실패 — 해당 항목은 null로 응답한다", e);
            return null;
        }
    }

    /**
     * 생성은 전용 풀에서만 수행한다. 요청 스레드는 결과를 기다리지만,
     * 실제 LLM 대기는 격리된 스레드에서 일어나므로 동시 생성 수가 풀 크기로 제한된다.
     */
    private DummyReportLlmClient.GenerationOutcome generateInIsolatedPool(String youtubeVideoId) {
        Future<DummyReportLlmClient.GenerationOutcome> future;
        try {
            future = dummyReportExecutor.submit(() -> llmClient.generate(youtubeVideoId));
        } catch (RejectedExecutionException e) {
            log.warn("더미 리포트 생성 거절 (풀 포화) - videoId: {}", youtubeVideoId);
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_BUSY);
        }

        try {
            return future.get(readTimeoutSeconds + timeoutMarginSeconds, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            log.error("더미 리포트 생성 타임아웃 - videoId: {}, 대기: {}s",
                    youtubeVideoId, readTimeoutSeconds + timeoutMarginSeconds);
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);
        } catch (ExecutionException e) {
            log.error("더미 리포트 생성 실패 - videoId: {}", youtubeVideoId, e.getCause());
            throw new DummyReportHandler(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);
        }
    }
}
