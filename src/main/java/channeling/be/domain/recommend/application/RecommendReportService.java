package channeling.be.domain.recommend.application;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.domain.recommend.presentation.RecommendReportConverter;
import channeling.be.domain.recommend.presentation.RecommendReportResDTO;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.global.infrastructure.kafka.dto.producer.RecommendReportKafkaEvent;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.RecommendHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
@Slf4j
public class RecommendReportService {

    // 생성 완료 후 이 기간이 지나면 stale로 보고 재생성 허용 (lazy)
    private static final Duration STALE_AFTER = Duration.ofDays(7);

    private final PoolVideoRepository poolVideoRepository;
    private final RecommendReportRepository recommendReportRepository;
    private final RecommendReportWriter reportWriter;
    private final RecommendReportConverter reportConverter;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 추천 영상 클릭 시 리포트 생성/조회.
     * - COMPLETED & fresh → 캐시 반환 (LLM 호출 0)
     * - PENDING → 생성 중 응답
     * - 없음/stale/FAILED → PENDING 선점 후 Kafka 발행 → 생성 시작 응답
     */
    @Transactional
    public RecommendReportResDTO.Created generate(Member member, Long poolVideoId) {
        PoolVideo poolVideo = poolVideoRepository.findById(poolVideoId)
                .orElseThrow(() -> new RecommendHandler(ErrorStatus._POOL_VIDEO_NOT_FOUND));

        String youtubeVideoId = poolVideo.getYoutubeVideoId();

        RecommendReport existing = recommendReportRepository.findByYoutubeVideoId(youtubeVideoId).orElse(null);
        if (existing != null) {
            // COMPLETED & fresh, 또는 PENDING(진행 중) → 재생성 없이 식별자만 반환
            boolean cachedOrInProgress =
                    (existing.getStatus() == RecommendReportStatus.COMPLETED && isFresh(existing))
                            || existing.getStatus() == RecommendReportStatus.PENDING;
            if (!cachedOrInProgress) {
                // stale COMPLETED 또는 FAILED → 재생성
                existing.reopen(poolVideo);
                publish(existing, member.getId());
            }
            return RecommendReportResDTO.Created.of(existing);
        }

        // 최초 생성 — unique(youtube_video_id) 선점으로 동시 MISS 중복 생성 방지.
        // 삽입은 REQUIRES_NEW(reportWriter)로 분리 — 충돌 시 현재 트랜잭션이 오염되지 않아 안전하게 재조회한다.
        RecommendReport report;
        try {
            report = reportWriter.insertPending(youtubeVideoId, poolVideoId);
        } catch (DataIntegrityViolationException e) {
            // 동시 요청이 먼저 선점 → 진행 중으로 간주, 식별자만 반환
            RecommendReport concurrent = recommendReportRepository.findByYoutubeVideoId(youtubeVideoId)
                    .orElseThrow(() -> new RecommendHandler(ErrorStatus._POOL_VIDEO_NOT_FOUND));
            return RecommendReportResDTO.Created.of(concurrent);
        }

        publish(report, member.getId());
        return RecommendReportResDTO.Created.of(report);
    }

    @Transactional(readOnly = true)
    public ReportResDto.OverviewReport getOverview(Long poolVideoId) {
        return reportConverter.toOverview(getCompletedReport(poolVideoId));
    }

    @Transactional(readOnly = true)
    public ReportResDto.AnalysisReport getAnalysis(Long poolVideoId) {
        PoolVideo poolVideo = getPoolVideo(poolVideoId);
        return reportConverter.toAnalysis(getCompletedReport(poolVideo), poolVideo);
    }

    @Transactional(readOnly = true)
    public ReportResDto.getCommentsByType getComments(Long poolVideoId, CommentType commentType) {
        return reportConverter.toCommentsByType(getReport(poolVideoId), commentType);
    }

    private PoolVideo getPoolVideo(Long poolVideoId) {
        return poolVideoRepository.findById(poolVideoId)
                .orElseThrow(() -> new RecommendHandler(ErrorStatus._POOL_VIDEO_NOT_FOUND));
    }

    private RecommendReport getReport(Long poolVideoId) {
        return getReport(getPoolVideo(poolVideoId));
    }

    private RecommendReport getReport(PoolVideo poolVideo) {
        return recommendReportRepository.findByYoutubeVideoId(poolVideo.getYoutubeVideoId())
                .orElseThrow(() -> new RecommendHandler(ErrorStatus._RECOMMEND_REPORT_NOT_FOUND));
    }

    private RecommendReport getCompletedReport(Long poolVideoId) {
        return getCompletedReport(getPoolVideo(poolVideoId));
    }

    // 추천 리포트는 4개 blob이 한 번에 채워지므로 all-or-nothing으로 판단한다.
    private RecommendReport getCompletedReport(PoolVideo poolVideo) {
        RecommendReport report = getReport(poolVideo);
        if (report.getStatus() != RecommendReportStatus.COMPLETED) {
            throw new RecommendHandler(ErrorStatus._RECOMMEND_REPORT_NOT_READY);
        }
        return report;
    }

    private boolean isFresh(RecommendReport report) {
        LocalDateTime generatedAt = report.getGeneratedAt();
        return generatedAt != null && generatedAt.isAfter(LocalDateTime.now().minus(STALE_AFTER));
    }

    private void publish(RecommendReport report, Long userId) {
        eventPublisher.publishEvent(new RecommendReportKafkaEvent(
                report.getId(), report.getYoutubeVideoId(), userId));
    }
}
