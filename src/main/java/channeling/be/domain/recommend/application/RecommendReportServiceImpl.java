package channeling.be.domain.recommend.application;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.domain.recommend.presentation.dto.RecommendReportConverter;
import channeling.be.domain.recommend.presentation.dto.RecommendReportResDTO;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.global.infrastructure.kafka.dto.producer.RecommendReportKafkaEvent;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.RecommendHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
@Slf4j
public class RecommendReportServiceImpl implements RecommendReportService {

    // 생성 완료 후 이 기간이 지나면 stale로 보고 재생성 허용 (lazy)
    private static final Duration STALE_AFTER = Duration.ofDays(7);
    // PENDING이 이 기간 이상 고착되면 stuck(서버 다운/오류로 전이 실패)으로 보고 재선점 허용
    private static final Duration STUCK_AFTER = Duration.ofMinutes(30);

    private final PoolVideoRepository poolVideoRepository;
    private final RecommendReportRepository recommendReportRepository;
    private final RecommendReportConverter reportConverter;
    private final ApplicationEventPublisher eventPublisher;

    /**
     * 추천 영상 클릭 시 리포트 생성/조회.
     * 재생성 대상 판정(최초생성/stale/FAILED/stuck)과 동시성 제어를 단일 원자 upsert로 처리하고,
     * 선점에 성공한 요청만 Kafka를 발행한다.
     * - fresh COMPLETED / 진행 중 PENDING → 재생성 없이 식별자만 반환 (LLM 호출 0)
     * - 없음/stale COMPLETED/FAILED/stuck PENDING → PENDING 선점 후 Kafka 발행 → 생성 시작 응답
     */
    @Override
    @Transactional
    public RecommendReportResDTO.Created generate(Member member, Long poolVideoId) {
        PoolVideo poolVideo = poolVideoRepository.findById(poolVideoId)
                .orElseThrow(() -> new RecommendHandler(ErrorStatus._POOL_VIDEO_NOT_FOUND));

        String youtubeVideoId = poolVideo.getYoutubeVideoId();

        LocalDateTime now = LocalDateTime.now();
        int won = recommendReportRepository.preemptPending(
                youtubeVideoId, poolVideoId, now, now.minus(STALE_AFTER), now.minus(STUCK_AFTER));

        RecommendReport report = recommendReportRepository.findByYoutubeVideoId(youtubeVideoId)
                .orElseThrow(() -> new RecommendHandler(ErrorStatus._RECOMMEND_REPORT_NOT_FOUND));

        if (won == 1) {
            publish(report, member.getId());
        }
        return RecommendReportResDTO.Created.of(report);
    }

    @Override
    public ReportResDto.OverviewReport getOverview(Long poolVideoId) {
        return reportConverter.toOverview(getCompletedReport(poolVideoId));
    }

    @Override
    public ReportResDto.AnalysisReport getAnalysis(Long poolVideoId) {
        PoolVideo poolVideo = getPoolVideo(poolVideoId);
        return reportConverter.toAnalysis(getCompletedReport(poolVideo), poolVideo);
    }

    @Override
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

    private void publish(RecommendReport report, Long userId) {
        eventPublisher.publishEvent(new RecommendReportKafkaEvent(
                report.getId(), report.getYoutubeVideoId(), userId));
    }
}
