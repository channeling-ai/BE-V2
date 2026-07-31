package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

// FastAPI overview 결과 페이로드 (result 하위)
public record OverviewPayload(
        List<SummaryItem> summary,
        MetricsPayload metrics,
        @JsonProperty("comment_analysis") CommentAnalysisPayload commentAnalysis,
        @JsonProperty("overview_summary") ReportSummary overviewSummary,
        @JsonProperty("seo_summary")      ReportSummary seoSummary
) {

    // 영상 수치 지표
    public record MetricsPayload(
            Long view,
            @JsonProperty("view_channel_avg")    Double viewChannelAvg,
            @JsonProperty("like_count")          Long likeCount,
            @JsonProperty("like_channel_avg")    Double likeChannelAvg,
            @JsonProperty("comment_count")       Long commentCount,
            @JsonProperty("comment_channel_avg") Double commentChannelAvg,
            Integer concept,
            Integer seo,
            Double revisit
    ) {}

    // 댓글 반응 분석
    public record CommentAnalysisPayload(
            @JsonProperty("total_comment_count")     Long totalCommentCount,
            @JsonProperty("positive_count")          Long positiveCount,
            @JsonProperty("negative_count")          Long negativeCount,
            @JsonProperty("neutral_count")           Long neutralCount,
            @JsonProperty("advice_count")            Long adviceCount,
            @JsonProperty("positive_pct")            Double positivePct,
            @JsonProperty("negative_pct")            Double negativePct,
            @JsonProperty("neutral_pct")             Double neutralPct,
            @JsonProperty("advice_pct")              Double advicePct,
            @JsonProperty("representative_comments") List<RepresentativeComment> representativeComments,
            @JsonProperty("category_summaries")      CategorySummaries categorySummaries
    ) {}

    // 카테고리별 대표 댓글
    public record RepresentativeComment(
            String category,
            String content,
            String author,
            @JsonAlias("author_profile_image_url") String authorProfileImageUrl,
            @JsonAlias("published_at") String publishedAt,
            @JsonAlias("like_count")   Long likeCount
    ) {}

    // 영상 구간별 요약 항목
    public record SummaryItem(
            String time,
            String title,
            String content
    ) {}

    // 카테고리별 댓글 한줄 요약
    public record CategorySummaries(
            String positive,
            String negative,
            String neutral,
            String advice
    ) {}
}
