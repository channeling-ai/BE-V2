package channeling.be.domain.report.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.global.infrastructure.kafka.dto.consumer.OverviewPayload;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * FastAPI가 만든 4개 blob(summary/comment_analysis/metrics/algorithm_optimization)을
 * 일반 리포트와 동일한 응답 shape(OverviewReport/AnalysisReport/getCommentsByType)으로 변환한다.
 * 추천 리포트(jsonb 컬럼)와 체험용 더미 리포트(FastAPI 응답/Redis 캐시)가 공유한다.
 * 개요 요약은 별도 조회 API가 있는 일반 리포트와 달리 개요 응답에 함께 실어 보낸다.
 * blob에 없는 항목(retention, seo·analysis 요약 등)은 null로 내려간다.
 */
@Component
@RequiredArgsConstructor
public class ReportBlobConverter {

    private final ObjectMapper objectMapper;

    public ReportResDto.OverviewReport toOverview(Long reportId,
                                                  String summaryJson,
                                                  String commentJson,
                                                  String metricsJson,
                                                  String overviewSummaryJson) {
        OverviewPayload.MetricsPayload m = readMetrics(metricsJson);
        OverviewPayload.CommentAnalysisPayload ca = readCommentAnalysis(commentJson);

        return new ReportResDto.OverviewReport(
                reportId,
                m.view(), m.viewChannelAvg(),
                m.likeCount(), m.likeChannelAvg(),
                m.commentCount(), m.commentChannelAvg(),
                m.concept(), m.seo(),
                m.revisit() != null ? m.revisit().intValue() : null,
                summaryJson,
                ca.totalCommentCount(),
                ca.neutralCount(), ca.adviceCount(), ca.positiveCount(), ca.negativeCount(),
                ca.positivePct(), ca.negativePct(), ca.neutralPct(), ca.advicePct(),
                writeJson(ca.categorySummaries()),
                toRepresentativeComments(ca.representativeComments()),
                overviewSummaryJson
        );
    }

    public ReportResDto.AnalysisReport toAnalysis(Long reportId, String optimizationJson) {
        return new ReportResDto.AnalysisReport(
                reportId,
                null, // retentionGraph: blob에 없음
                null, // viewerRetentionAnalysis: blob에 없음
                optimizationJson
        );
    }

    public ReportResDto.getCommentsByType toCommentsByType(String commentJson, CommentType commentType) {
        OverviewPayload.CommentAnalysisPayload ca = readCommentAnalysis(commentJson);
        List<OverviewPayload.RepresentativeComment> comments =
                ca.representativeComments() != null ? ca.representativeComments() : List.of();

        List<ReportResDto.SingleCommentRes> filtered = comments.stream()
                .filter(rc -> mapCategory(rc.category()) == commentType)
                // 대표 댓글은 테이블에 영속되지 않아 commentId는 null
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
            throw new RuntimeException("리포트 metrics 파싱 실패", e);
        }
    }

    private OverviewPayload.CommentAnalysisPayload readCommentAnalysis(String json) {
        if (json == null) return emptyCommentAnalysis();
        try {
            OverviewPayload.CommentAnalysisPayload ca =
                    objectMapper.readValue(json, OverviewPayload.CommentAnalysisPayload.class);
            return ca != null ? ca : emptyCommentAnalysis();
        } catch (JsonProcessingException e) {
            throw new RuntimeException("리포트 comment_analysis 파싱 실패", e);
        }
    }

    private List<ReportResDto.RepresentativeCommentRes> toRepresentativeComments(
            List<OverviewPayload.RepresentativeComment> comments) {
        if (comments == null) return List.of();
        return comments.stream()
                .map(rc -> new ReportResDto.RepresentativeCommentRes(
                        rc.category(), rc.content(), rc.author(), rc.authorProfileImageUrl(),
                        rc.publishedAt(), rc.likeCount()))
                .toList();
    }

    private String writeJson(OverviewPayload.CategorySummaries categorySummaries) {
        if (categorySummaries == null) return null;
        try {
            return objectMapper.writeValueAsString(categorySummaries);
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
}
