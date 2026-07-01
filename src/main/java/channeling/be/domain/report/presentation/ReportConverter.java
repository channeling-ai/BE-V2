package channeling.be.domain.report.presentation;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.comment.domain.Comment;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.task.domain.Task;
import org.springframework.data.domain.Page;
import channeling.be.domain.video.domain.Video;

import java.time.LocalDate;
import java.time.Period;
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

    private static String toUploadedAgo(LocalDate uploadDate) {
        Period period = Period.between(uploadDate, LocalDate.now());
        if (period.getYears() > 0)      return period.getYears() + "년 전";
        if (period.getMonths() > 0)     return period.getMonths() + "개월 전";
        if (period.getDays() >= 7)      return (period.getDays() / 7) + "주 전";
        if (period.getDays() > 0)       return period.getDays() + "일 전";
        return "오늘";
    }

    public static ReportResDto.AnalysisReport toAnalysis(Report report, Channel channel, Video video) {
        return new ReportResDto.AnalysisReport(
                report.getId(),
                new ReportResDto.AnalysisReport.VideoInfo(
                        report.getTitle(),
                        video.getVideoCategory(),
                        channel.getName(),
                        report.getUpdatedAt(),
                        toUploadedAgo(video.getUploadDate().toLocalDate())
                ),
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
