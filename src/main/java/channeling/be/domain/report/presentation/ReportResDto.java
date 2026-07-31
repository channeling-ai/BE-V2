package channeling.be.domain.report.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.task.domain.TaskStatus;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonRawValue;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalDateTime;
import java.util.List;

public class ReportResDto {
    public record getReportAnalysisStatus(
            Long reportId,
            TaskStatus overviewStatus,
            TaskStatus analysisStatus,
            TaskStatus ideaStatus
    ) {
    }

    public record getCommentsByType(
            CommentType commentType,
            List<SingleCommentRes> commentList
    ) {
    }
    public record SingleCommentRes(
            CommentType commentType,
            Long commentId,
            String content
    ) {
    }

    public record createReport(
            Long reportId,
            Long videoId
    ) {
    }
    public record deleteReport(
            @Schema(description = "삭제된 리포트 아이디")
            Long reportId
    ) {
    }

    public record OverviewReport(
        @Schema(description = "리포트 ID (기본키)")
        Long reportId,
        @Schema(description = "개요-영상평가-조회수")
        Long view,
        @Schema(description = "개요-영상평가-조회수-채널평균")
        Double viewChannelAvg,
        @Schema(description = "개요-영상평가-좋아요수")
        Long likeCount,
        @Schema(description = "개요-영상평가-좋아요수-채널평균")
        Double likeChannelAvg,
        @Schema(description = "개요-영상평가-댓글수")
        Long comment,
        @Schema(description = "개요-영상평가-댓글수-채널평균")
        Double commentChannelAvg,
        @Schema(description = "개요-영상평가-컨셉일관성")
        Integer concept,
        @Schema(description = "개요-영상평가-seo구성")
        Integer seo,
        @Schema(description = "개요-영상평가-재방문률")
        Integer revisit,

        @Schema(description = "개요-영상요약 (JSON 배열 문자열)")
        @JsonRawValue
        String summary,

        @Schema(description = "총 댓글 수")
        Long totalCommentCount,
        @Schema(description = "개요-댓글반응-중립댓글수")
        Long neutralComment,
        @Schema(description = "개요-댓글반응-조언댓글수")
        Long adviceComment,
        @Schema(description = "개요-댓글반응-긍정댓글수")
        Long positiveComment,
        @Schema(description = "개요-댓글반응-부정댓글수")
        Long negativeComment,
        @Schema(description = "긍정 비율")
        Double positiveCommentPercent,
        @Schema(description = "부정 비율")
        Double negativeCommentPercent,
        @Schema(description = "중립 비율")
        Double neutralCommentPercent,
        @Schema(description = "조언 비율")
        Double adviceCommentPercent,
        @Schema(description = "카테고리별 댓글 한줄 요약 JSON")
        @JsonRawValue
        String commentSummary,
        @Schema(description = "카테고리별 대표 댓글 목록")
        List<RepresentativeCommentRes> comments,
        @Schema(description = "overview 요약 JSON")
        @JsonRawValue
        String overviewSummary
    ) {}

    public record RepresentativeCommentRes(
        @Schema(description = "댓글 카테고리 (positive/negative/neutral/advice)")
        String category,
        String content,
        String author,
        @Schema(description = "작성자 프로필 이미지 URL")
        String authorProfileImageUrl,
        @Schema(description = "댓글 작성 시각")
        String publishedAt,
        Long likeCount
    ) {}

    public record AnalysisReport (
        @Schema(description = "리포트 ID (기본키)")
        @JsonProperty("reportId") Long reportId,
        @Schema(description = "시청률 그래프 정보")
        @JsonRawValue
        @JsonProperty("retentionGraph") String retentionGraph,
        @Schema(description = "시청자 분석")
        @JsonRawValue
        @JsonProperty("viewerRetentionAnalysis") String viewerRetentionAnalysis,
        @Schema(description = "알고리즘 최적화")
        @JsonRawValue
        @JsonProperty("algorithmOptimization") String algorithmOptimization
    ) {
    }

    public record SummaryReport(
        @Schema(description = "리포트 ID (기본키)")
        Long reportId,
        @Schema(description = "overview 요약 JSON (미완료 시 null)")
        @JsonRawValue
        String overviewSummary,
        @Schema(description = "seo 요약 JSON (미완료 시 null)")
        @JsonRawValue
        String seoSummary,
        @Schema(description = "analysis(이탈) 요약 JSON (미완료 시 null)")
        @JsonRawValue
        String analysisSummary
    ) {}


    public record ReportItem(
        Long reportId,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ss")
        LocalDateTime createdAt,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
        LocalDate startDate,
        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd")
        LocalDate endDate
    ) {}

    public record ReportListRes(
        long totalReportCount,
        int page,
        int size,
        boolean hasNext,
        List<ReportItem> reportList
    ) {}

}
