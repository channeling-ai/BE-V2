package channeling.be.domain.report.presentation;

import channeling.be.domain.comment.domain.Comment;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.task.domain.Task;
import org.springframework.data.domain.Page;

import java.util.List;
import java.util.stream.Collectors;

public class ReportConverter {
    public static ReportResDto.getReportAnalysisStatus toReportAnalysisStatus(Task task, Report report) {
        return new ReportResDto.getReportAnalysisStatus(
                report.getId(),
                task.getOverviewStatus(),
                task.getAnalysisStatus(),
                task.getIdeaStatus());
    }

    public static ReportResDto.getCommentsByType toCommentsByType(CommentType commentType, List<Comment> commentList) {
        return new ReportResDto.getCommentsByType(
                commentType,
                commentList.stream()
                        .map(ReportConverter::toSingleCommentRes)
                        .collect(Collectors.toList())
        );
    }

    private static ReportResDto.SingleCommentRes toSingleCommentRes(Comment comment) {
        return new ReportResDto.SingleCommentRes(comment.getCommentType(), comment.getId(), comment.getContent());
    }

    public static ReportResDto.SummaryReport toSummary(Report report) {
        return new ReportResDto.SummaryReport(
                report.getId(),
                report.getOverviewSummary(),
                report.getSeoSummary(),
                report.getAnalysisSummary()
        );
    }

    public static ReportResDto.OverviewReport toOverview(Report report, List<Comment> comments) {
        return new ReportResDto.OverviewReport(
                report.getId(),
                report.getView(),
                report.getViewChannelAvg(),
                report.getLikeCount(),
                report.getLikeChannelAvg(),
                report.getComment(),
                report.getCommentChannelAvg(),
                report.getConcept(),
                report.getSeo(),
                report.getRevisit(),
                report.getSummary(),
                report.getTotalCommentCount(),
                report.getNeutralComment(),
                report.getAdviceComment(),
                report.getPositiveComment(),
                report.getNegativeComment(),
                report.getPositiveCommentPercent(),
                report.getNegativeCommentPercent(),
                report.getNeutralCommentPercent(),
                report.getAdviceCommentPercent(),
                report.getCommentSummary(),
                comments.stream()
                        .map(ReportConverter::toRepresentativeCommentRes)
                        .collect(Collectors.toList()),
                report.getOverviewSummary()
        );
    }

    private static ReportResDto.RepresentativeCommentRes toRepresentativeCommentRes(Comment comment) {
        return new ReportResDto.RepresentativeCommentRes(
                toCategory(comment.getCommentType()),
                comment.getContent(),
                comment.getAuthor(),
                null, // published_at은 Comment 테이블에 저장되지 않음
                comment.getLikeCount()
        );
    }

    private static String toCategory(CommentType commentType) {
        return switch (commentType) {
            case POSITIVE -> "positive";
            case NEGATIVE -> "negative";
            case NEUTRAL -> "neutral";
            case ADVICE_OPINION -> "advice";
        };
    }

    public static ReportResDto.AnalysisReport toAnalysis(Report report) {
        return new ReportResDto.AnalysisReport(
                report.getId(),
                report.getRetentionGraph(),
                report.getLeaveAnalyze(),
                report.getOptimization()
        );
    }

    public static ReportResDto.ReportListRes toReportListRes(
            Page<ReportRepository.ReportListItem> reportPage, int page, int size) {
        List<ReportResDto.ReportItem> items = reportPage.getContent().stream()
                .map(r -> new ReportResDto.ReportItem(
                        r.getReportId(),
                        r.getCreatedAt(),
                        r.getStartDate(),
                        r.getEndDate()
                ))
                .toList();
        return new ReportResDto.ReportListRes(
                reportPage.getTotalElements(),
                page,
                size,
                reportPage.hasNext(),
                items
        );
    }
}
