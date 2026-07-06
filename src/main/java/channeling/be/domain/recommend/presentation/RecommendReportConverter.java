package channeling.be.domain.recommend.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.global.infrastructure.kafka.dto.consumer.OverviewPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

/**
 * 추천 리포트의 저장 blob(summary/comment_analysis/metrics/algorithm_optimization)을
 * 일반 리포트와 동일한 응답 shape(OverviewReport/AnalysisReport/getCommentsByType)으로 변환한다.
 * 추천 리포트가 생성하지 않는 항목(overview_summary, retention 등)은 null로 내려간다.
 */
@Component
@RequiredArgsConstructor
public class RecommendReportConverter {

    private final ObjectMapper objectMapper;

    public ReportResDto.OverviewReport toOverview(RecommendReport report) {
        OverviewPayload.MetricsPayload m = readMetrics(report.getMetricsJson());
        OverviewPayload.CommentAnalysisPayload ca = readCommentAnalysis(report.getCommentJson());

        return new ReportResDto.OverviewReport(
                report.getId(),
                m.view(), m.viewChannelAvg(),
                m.likeCount(), m.likeChannelAvg(),
                m.commentCount(), m.commentChannelAvg(),
                m.concept(), m.seo(),
                m.revisit() != null ? m.revisit().intValue() : null,
                report.getSummaryJson(),
                ca.totalCommentCount(),
                ca.neutralCount(), ca.adviceCount(), ca.positiveCount(), ca.negativeCount(),
                ca.positivePct(), ca.negativePct(), ca.neutralPct(), ca.advicePct(),
                writeCommentSummary(ca.representativeComments()),
                null // overview_summary: 추천 리포트는 생성하지 않음
        );
    }

    public ReportResDto.AnalysisReport toAnalysis(RecommendReport report, PoolVideo poolVideo) {
        return new ReportResDto.AnalysisReport(
                report.getId(),
                new ReportResDto.AnalysisReport.VideoInfo(
                        poolVideo.getTitle(),
                        poolVideo.getCategory(),
                        poolVideo.getChannelPool() != null ? poolVideo.getChannelPool().getChannelTitle() : null,
                        report.getUpdatedAt(),
                        toUploadedAgo(poolVideo.getPublishedAt())
                ),
                null, // retentionGraph: 추천 리포트는 생성하지 않음
                null, // viewerRetentionAnalysis: 추천 리포트는 생성하지 않음
                report.getOptimizationJson()
        );
    }

    public ReportResDto.getCommentsByType toCommentsByType(RecommendReport report, CommentType commentType) {
        OverviewPayload.CommentAnalysisPayload ca = readCommentAnalysis(report.getCommentJson());
        List<OverviewPayload.RepresentativeComment> comments =
                ca.representativeComments() != null ? ca.representativeComments() : List.of();

        List<ReportResDto.SingleCommentRes> filtered = comments.stream()
                .filter(rc -> mapCategory(rc.category()) == commentType)
                // 추천 대표 댓글은 테이블에 영속되지 않아 commentId는 null
                .map(rc -> new ReportResDto.SingleCommentRes(commentType, null, rc.content()))
                .toList();

        return new ReportResDto.getCommentsByType(commentType, filtered);
    }

    private OverviewPayload.MetricsPayload readMetrics(String json) {
        if (json == null) return emptyMetrics();
        try {
            OverviewPayload.MetricsPayload m = objectMapper.readValue(json, OverviewPayload.MetricsPayload.class);
            return m != null ? m : emptyMetrics();
        } catch (JsonProcessingException e) {
            throw new RuntimeException("추천 리포트 metrics 파싱 실패", e);
        }
    }

    private OverviewPayload.CommentAnalysisPayload readCommentAnalysis(String json) {
        if (json == null) return emptyCommentAnalysis();
        try {
            OverviewPayload.CommentAnalysisPayload ca =
                    objectMapper.readValue(json, OverviewPayload.CommentAnalysisPayload.class);
            return ca != null ? ca : emptyCommentAnalysis();
        } catch (JsonProcessingException e) {
            throw new RuntimeException("추천 리포트 comment_analysis 파싱 실패", e);
        }
    }

    private String writeCommentSummary(List<OverviewPayload.RepresentativeComment> comments) {
        if (comments == null) return null;
        try {
            return objectMapper.writeValueAsString(comments);
        } catch (JsonProcessingException e) {
            return null;
        }
    }

    private OverviewPayload.MetricsPayload emptyMetrics() {
        return new OverviewPayload.MetricsPayload(null, null, null, null, null, null, null, null, null);
    }

    private OverviewPayload.CommentAnalysisPayload emptyCommentAnalysis() {
        return new OverviewPayload.CommentAnalysisPayload(
                null, null, null, null, null, null, null, null, null, null, null);
    }

    private CommentType mapCategory(String category) {
        if (category == null) return CommentType.NEUTRAL;
        return switch (category.toLowerCase()) {
            case "positive" -> CommentType.POSITIVE;
            case "negative" -> CommentType.NEGATIVE;
            case "neutral"  -> CommentType.NEUTRAL;
            case "advice"   -> CommentType.ADVICE_OPINION;
            default -> CommentType.NEUTRAL;
        };
    }

    private String toUploadedAgo(java.time.LocalDateTime publishedAt) {
        if (publishedAt == null) return null;
        Period period = Period.between(publishedAt.toLocalDate(), LocalDate.now());
        if (period.getYears() > 0)  return period.getYears() + "년 전";
        if (period.getMonths() > 0) return period.getMonths() + "개월 전";
        if (period.getDays() >= 7)  return (period.getDays() / 7) + "주 전";
        if (period.getDays() > 0)   return period.getDays() + "일 전";
        return "오늘";
    }
}
