package channeling.be.domain.recommend.presentation.dto;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.report.presentation.ReportBlobConverter;
import channeling.be.domain.report.presentation.ReportResDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 추천 리포트 엔티티의 blob 컬럼을 공용 변환기에 넘겨 일반 리포트와 동일한 응답 shape으로 만든다.
 */
@Component
@RequiredArgsConstructor
public class RecommendReportConverter {

    private final ReportBlobConverter blobConverter;

    public ReportResDto.OverviewReport toOverview(RecommendReport report) {
        return blobConverter.toOverview(
                report.getId(),
                report.getSummaryJson(),
                report.getCommentJson(),
                report.getMetricsJson(),
                report.getOverviewSummaryJson()
        );
    }

    public ReportResDto.AnalysisReport toAnalysis(RecommendReport report, PoolVideo poolVideo) {
        return blobConverter.toAnalysis(report.getId(), report.getOptimizationJson());
    }

    public ReportResDto.getCommentsByType toCommentsByType(RecommendReport report, CommentType commentType) {
        return blobConverter.toCommentsByType(report.getCommentJson(), commentType);
    }
}
