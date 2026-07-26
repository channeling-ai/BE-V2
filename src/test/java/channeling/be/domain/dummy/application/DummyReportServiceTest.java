package channeling.be.domain.dummy.application;

import channeling.be.domain.dummy.infrastructure.DummyReportCache;
import channeling.be.domain.dummy.infrastructure.DummyReportLlmClient;
import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.GeneralException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.BDDMockito.willThrow;

@ExtendWith(MockitoExtension.class)
class DummyReportServiceTest {

    private static final String URL = "https://youtu.be/dQw4w9WgXcQ";
    private static final String VIDEO_ID = "dQw4w9WgXcQ";
    private static final String TOKEN = "lock-token";
    private static final String IP = "203.0.113.7";

    @Mock RecommendReportRepository recommendReportRepository;
    @Mock DummyReportCache dummyReportCache;
    @Mock DummyReportLock dummyReportLock;
    @Mock DummyReportRateLimiter rateLimiter;
    @Mock DummyReportBudget budget;
    @Mock DummyReportLlmClient llmClient;

    ThreadPoolTaskExecutor executor;
    DummyReportServiceImpl service;

    @BeforeEach
    void setUp() {
        executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1);
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();

        service = new DummyReportServiceImpl(
                recommendReportRepository, dummyReportCache, dummyReportLock,
                rateLimiter, budget, llmClient, executor, new ObjectMapper());
        // 기본은 "제한에 걸리지 않은 상태" — 게이트 자체를 검증하는 테스트에서만 따로 덮어쓴다
        lenient().when(rateLimiter.tryConsume(anyString())).thenReturn(true);
        lenient().when(budget.isExhausted()).thenReturn(false);
        ReflectionTestUtils.setField(service, "readTimeoutSeconds", 5L);
        ReflectionTestUtils.setField(service, "timeoutMarginSeconds", 1L);
    }

    @AfterEach
    void tearDown() {
        executor.shutdown();
    }

    private RecommendReport completedReport() {
        RecommendReport report = RecommendReport.builder()
                .youtubeVideoId(VIDEO_ID)
                .status(RecommendReportStatus.PENDING)
                .build();
        report.complete("[{\"title\":\"A\"}]", "{\"total_comment_count\":10}", "{\"view\":5}",
                "{\"categoryList\":[]}", "{\"title\":\"요약\"}");
        return report;
    }

    private DummyReportLlmClient.GenerationOutcome outcome(DummyReportResDTO.Result result) {
        return new DummyReportLlmClient.GenerationOutcome(result, 0.01);
    }

    private DummyReportResDTO.Result generated() {
        return new DummyReportResDTO.Result(
                VIDEO_ID, DummyReportResDTO.Source.GENERATED, null, null, null, null, null, null);
    }

    @Test
    void invalidUrl_throwsBadRequest_withoutTouchingCacheOrLlm() {
        assertThatThrownBy(() -> service.generate("https://vimeo.com/123", IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_INVALID_URL);

        verify(dummyReportCache, never()).get(anyString());
        verify(llmClient, never()).generate(anyString());
    }

    @Test
    void completedRecommendReport_isReusedWithoutLlmCall() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID))
                .willReturn(Optional.of(completedReport()));

        DummyReportResDTO.Result result = service.generate(URL, IP);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.RECOMMEND);
        assertThat(result.metrics().get("view").asInt()).isEqualTo(5);
        verify(llmClient, never()).generate(anyString());
        // 추천 테이블은 읽기 전용 — 더미 결과를 캐시에 다시 쓰지도 않는다
        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void pendingRecommendReport_isNotReused_andFallsThroughToGeneration() {
        RecommendReport pending = RecommendReport.builder()
                .youtubeVideoId(VIDEO_ID)
                .status(RecommendReportStatus.PENDING)
                .build();
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.of(pending));
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        given(llmClient.generate(VIDEO_ID)).willReturn(outcome(generated()));

        DummyReportResDTO.Result result = service.generate(URL, IP);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.GENERATED);
    }

    @Test
    void cacheHit_returnsCachedResultWithoutLlmCall() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.of(generated()));

        DummyReportResDTO.Result result = service.generate(URL, IP);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.CACHE);
        verify(llmClient, never()).generate(anyString());
    }

    @Test
    void miss_generatesAndCachesResult() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        given(llmClient.generate(VIDEO_ID)).willReturn(outcome(generated()));

        DummyReportResDTO.Result result = service.generate(URL, IP);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.GENERATED);
        verify(dummyReportCache).put(VIDEO_ID, result);
    }

    @Test
    void generationFailure_throwsBadGateway_andDoesNotCache() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        willThrow(new DummyReportLlmClient.DummyReportGenerationException("boom"))
                .given(llmClient).generate(VIDEO_ID);

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);

        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void generationHang_timesOut_throwsBadGateway_andDoesNotCache() {
        ReflectionTestUtils.setField(service, "readTimeoutSeconds", 0L);
        ReflectionTestUtils.setField(service, "timeoutMarginSeconds", 1L);
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        given(llmClient.generate(VIDEO_ID)).willAnswer(invocation -> {
            Thread.sleep(10_000); // HTTP 타임아웃 밖에서 멈춘 상황
            return generated();
        });

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_GENERATION_FAILED);

        verify(dummyReportCache, never()).put(anyString(), any());
    }

    @Test
    void hitPaths_doNotTakeLock() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.of(generated()));

        service.generate(URL, IP);

        verify(dummyReportLock, never()).acquire(anyString());
    }

    @Test
    void lockHeldByAnotherRequest_throwsAlreadyGenerating_withoutLlmCall() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_ALREADY_GENERATING);

        verify(llmClient, never()).generate(anyString());
        // 남의 락을 건드리지 않는다
        verify(dummyReportLock, never()).release(anyString(), anyString());
    }

    @Test
    void lockIsReleasedAfterCachePut_onSuccess() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        given(llmClient.generate(VIDEO_ID)).willReturn(outcome(generated()));

        service.generate(URL, IP);

        // 순서가 반대면 해제와 캐시 반영 사이에 들어온 요청이 다시 생성한다
        InOrder inOrder = inOrder(dummyReportCache, dummyReportLock);
        inOrder.verify(dummyReportCache).put(anyString(), any());
        inOrder.verify(dummyReportLock).release(VIDEO_ID, TOKEN);
    }

    @Test
    void lockIsReleased_evenWhenGenerationFails() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        willThrow(new DummyReportLlmClient.DummyReportGenerationException("boom"))
                .given(llmClient).generate(VIDEO_ID);

        assertThatThrownBy(() -> service.generate(URL, IP)).isInstanceOf(GeneralException.class);

        // 해제되지 않으면 TTL 동안 그 영상은 재시도조차 못 한다
        verify(dummyReportLock).release(VIDEO_ID, TOKEN);
    }

    @Test
    void concurrentRequestsForSameVideo_generateExactlyOnce() throws Exception {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        // 실제 락과 같은 배타 동작: 첫 호출만 토큰을 받는다
        AtomicBoolean taken = new AtomicBoolean(false);
        given(dummyReportLock.acquire(VIDEO_ID))
                .willAnswer(invocation -> taken.compareAndSet(false, true) ? Optional.of(TOKEN) : Optional.empty());
        given(llmClient.generate(VIDEO_ID)).willReturn(outcome(generated()));

        ExecutorService callers = Executors.newFixedThreadPool(2);
        try {
            CountDownLatch start = new CountDownLatch(1);
            Callable<Object> call = () -> {
                start.await();
                try {
                    return service.generate(URL, IP);
                } catch (GeneralException e) {
                    return e.getCode();
                }
            };
            Future<Object> first = callers.submit(call);
            Future<Object> second = callers.submit(call);
            start.countDown();

            assertThat(List.of(first.get(5, TimeUnit.SECONDS), second.get(5, TimeUnit.SECONDS)))
                    .anySatisfy(r -> assertThat(r).isInstanceOf(DummyReportResDTO.Result.class))
                    .anySatisfy(r -> assertThat(r).isEqualTo(ErrorStatus._DUMMY_REPORT_ALREADY_GENERATING));
        } finally {
            callers.shutdownNow();
        }

        verify(llmClient, times(1)).generate(VIDEO_ID);
    }

    @Test
    void rateLimitExceeded_throwsRateLimited_beforeAnyLookup() {
        given(rateLimiter.tryConsume(IP)).willReturn(false);

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_RATE_LIMITED);

        // 제한에 걸린 요청은 Redis/DB 조회조차 하지 않는다
        verify(recommendReportRepository, never()).findWithVideoByYoutubeVideoId(anyString());
        verify(dummyReportCache, never()).get(anyString());
        verify(llmClient, never()).generate(anyString());
    }

    @Test
    void invalidUrl_isRejectedBeforeConsumingRateLimit() {
        assertThatThrownBy(() -> service.generate("https://vimeo.com/123", IP))
                .isInstanceOf(GeneralException.class);

        // 파싱조차 안 되는 요청으로 정상 사용자의 한도를 깎지 않는다
        verify(rateLimiter, never()).tryConsume(anyString());
    }

    @Test
    void everyRequestConsumesRateLimit_evenOnCacheHit() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.of(generated()));

        service.generate(URL, IP);

        verify(rateLimiter).tryConsume(IP);
    }

    @Test
    void budgetExhausted_throwsServiceUnavailable_withoutGenerating() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(budget.isExhausted()).willReturn(true);

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_BUDGET_EXHAUSTED);

        verify(llmClient, never()).generate(anyString());
        // 예산 게이트에서 막혔으면 락도 잡지 않는다 — 잡았다가 풀면 그 사이 요청이 헛돈다
        verify(dummyReportLock, never()).acquire(anyString());
    }

    @Test
    void budgetExhausted_stillServesCacheHit() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.of(generated()));
        lenient().when(budget.isExhausted()).thenReturn(true);

        DummyReportResDTO.Result result = service.generate(URL, IP);

        // 비용이 0인 경로까지 막으면 소진된 날 데모가 통째로 죽는다
        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.CACHE);
    }

    @Test
    void budgetExhausted_stillServesRecommendHit() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID))
                .willReturn(Optional.of(completedReport()));
        lenient().when(budget.isExhausted()).thenReturn(true);

        DummyReportResDTO.Result result = service.generate(URL, IP);

        assertThat(result.source()).isEqualTo(DummyReportResDTO.Source.RECOMMEND);
    }

    @Test
    void successfulGeneration_accumulatesActualCost() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        given(llmClient.generate(VIDEO_ID))
                .willReturn(new DummyReportLlmClient.GenerationOutcome(generated(), 0.042));

        service.generate(URL, IP);

        verify(budget).add(0.042);
    }

    @Test
    void failedGeneration_doesNotAccumulateCost() {
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));
        willThrow(new DummyReportLlmClient.DummyReportGenerationException("boom"))
                .given(llmClient).generate(VIDEO_ID);

        assertThatThrownBy(() -> service.generate(URL, IP)).isInstanceOf(GeneralException.class);

        // 나가지 않은 비용을 예산에서 깎지 않는다
        verify(budget, never()).add(anyDouble());
    }

    @Test
    void poolSaturated_throwsTooManyRequests() {
        executor.shutdown(); // 이후 submit은 즉시 거절 — 풀 포화와 동일한 경로
        given(recommendReportRepository.findWithVideoByYoutubeVideoId(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportCache.get(VIDEO_ID)).willReturn(Optional.empty());
        given(dummyReportLock.acquire(VIDEO_ID)).willReturn(Optional.of(TOKEN));

        assertThatThrownBy(() -> service.generate(URL, IP))
                .isInstanceOf(GeneralException.class)
                .extracting(e -> ((GeneralException) e).getCode())
                .isEqualTo(ErrorStatus._DUMMY_REPORT_BUSY);

        verify(llmClient, never()).generate(anyString());
    }
}
