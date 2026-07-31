package channeling.be.domain.report.application;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.domain.PageType;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.report.presentation.dto.ReportResDTO;
import channeling.be.domain.video.domain.VideoType;
import org.springframework.data.domain.Page;

import java.time.LocalDate;

public interface ReportService {

	Page<ReportResDTO.VideoReportBrief> getChannelReportListByType(
		Long channelId,
		VideoType type,
		int page,
		int size
	);
    ReportResDto.getReportAnalysisStatus getReportAnalysisStatus(Member member, Long reportId);

	Report getReportByIdAndMember(Long reportId, Member member);

	ReportResDto.getCommentsByType getCommentsByType(Report report, CommentType commentType);

    ReportResDto.createReport createReport(Member member, Long videoId, LocalDate startDate, LocalDate endDate);

	Report checkReport(Long reportId, PageType type, Member member);

	ReportResDto.OverviewReport getOverview(Report report);

	ReportResDto.deleteReport deleteReport(Member member, Long reportId);

	ReportResDto.ReportListRes getReportListByVideo(Member member, Long videoId, int page, int size);
}
