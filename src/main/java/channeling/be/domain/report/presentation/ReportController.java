package channeling.be.domain.report.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.application.ReportService;
import channeling.be.domain.report.domain.PageType;
import channeling.be.domain.report.domain.Report;
import channeling.be.response.exception.handler.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RequiredArgsConstructor
@RestController
@RequestMapping("/reports")
public class ReportController implements ReportSwagger {

    private final ReportService reportService;
    @Override
    @GetMapping("/{report-id}/status")
    public ApiResponse<ReportResDto.getReportAnalysisStatus> getReportAnalysisStatus(
            @PathVariable("report-id") Long reportId,
            @LoginMember Member member) {
        return ApiResponse.onSuccess(reportService.getReportAnalysisStatus(member, reportId));
    }

    @Override
    @GetMapping("/{report-id}/comments")
    public ApiResponse<ReportResDto.getCommentsByType> getCommentsByType(
            @PathVariable("report-id") Long reportId,
            @RequestParam(value = "type") CommentType commentType,
            @LoginMember Member member) {
        Report report = reportService.getReportByIdAndMember(reportId, member);
        return ApiResponse.onSuccess(reportService.getCommentsByType(report, commentType));

    }

    @Override
    @GetMapping("/{report-id}/overviews")
    public ApiResponse<ReportResDto.OverviewReport> getReportOverview(
            @PathVariable("report-id") Long reportId,
            @LoginMember Member loginMember) {
        Report report = reportService.checkReport(reportId, PageType.OVERVIEW, loginMember);
        return ApiResponse.onSuccess(ReportConverter.toOverview(report));
    }

    @Override
    @GetMapping("/{report-id}/analysis")
    public ApiResponse<ReportResDto.AnalysisReport> getReportAnalysis(
            @PathVariable("report-id") Long reportId,
            @LoginMember Member loginMember) {
        Report report = reportService.checkReport(reportId, PageType.ANALYSIS, loginMember);
        return ApiResponse.onSuccess(ReportConverter.toAnalysis(report));
    }

    @Override
    @GetMapping("/{report-id}/summary")
    public ApiResponse<ReportResDto.SummaryReport> getReportSummary(
            @PathVariable("report-id") Long reportId,
            @LoginMember Member loginMember) {
        Report report = reportService.getReportByIdAndMember(reportId, loginMember);
        return ApiResponse.onSuccess(ReportConverter.toSummary(report));
    }

    @Override
    @PostMapping("")
    public ApiResponse<ReportResDto.createReport> createReport(
            @Valid @RequestBody ReportReqDto.createReport request,
            @LoginMember Member member) {
        return ApiResponse.onSuccess(reportService.createReport(member, request.videoId(), request.startDate(), request.endDate()));
    }

    @Override
    @DeleteMapping("/{report-id}")
    public ApiResponse<ReportResDto.deleteReport> deleteReport(
            @PathVariable("report-id") Long reportId,
            @LoginMember Member member) {
        return ApiResponse.onSuccess(reportService.deleteReport(member, reportId));
    }
}
