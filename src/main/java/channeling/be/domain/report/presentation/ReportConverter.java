package channeling.be.domain.report.presentation;

import channeling.be.domain.comment.domain.Comment;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.task.domain.Task;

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

    public static ReportResDto.OverviewReport toOverview(Report report) {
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
                report.getOverviewSummary()
        );
    }

    public static ReportResDto.AnalysisReport toAnalysis(Report report) {
        return new ReportResDto.AnalysisReport(
                report.getId(),
                report.getLeaveAnalyze(),
                report.getOptimization(),
                report.getRetentionSummary(),
                report.getSeoSummary()
        );
    }

    public static ReportResDto.ReportListRes toReportListRes(List<Report> reports) {
        List<ReportResDto.ReportItem> items = reports.stream()
                .map(r -> new ReportResDto.ReportItem(
                        r.getId(),
                        r.getCreatedAt(),
                        r.getStartDate(),
                        r.getEndDate()
                ))
                .toList();
        return new ReportResDto.ReportListRes(items.size(), items);
    }
}
