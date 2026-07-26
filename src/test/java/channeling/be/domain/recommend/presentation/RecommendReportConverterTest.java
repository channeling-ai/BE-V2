package channeling.be.domain.recommend.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.presentation.dto.RecommendReportConverter;
import channeling.be.domain.report.presentation.ReportBlobConverter;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.video.domain.VideoCategory;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendReportConverterTest {

    // Spring Boot 기본과 동일하게 unknown 프로퍼티는 무시
    private final ObjectMapper objectMapper = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private final RecommendReportConverter converter =
            new RecommendReportConverter(new ReportBlobConverter(objectMapper));

    private static final String METRICS = """
            {"view":1000,"view_channel_avg":500.0,"like_count":100,"like_channel_avg":50.0,
             "comment_count":20,"comment_channel_avg":10.0,"concept":80,"seo":70,"revisit":60.5}""";
    private static final String COMMENT_ANALYSIS = """
            {"total_comment_count":20,"positive_count":10,"negative_count":2,"neutral_count":5,"advice_count":3,
             "positive_pct":50.0,"negative_pct":10.0,"neutral_pct":25.0,"advice_pct":15.0,
             "representative_comments":[
               {"category":"positive","content":"좋아요","author":"a","published_at":"2024","like_count":5},
               {"category":"advice","content":"이렇게 해봐","author":"b","published_at":"2024","like_count":3}]}""";
    private static final String SUMMARY = "[{\"time\":\"0:00\",\"title\":\"intro\",\"content\":\"...\"}]";
    private static final String OPTIMIZATION = "{\"categoryList\":[],\"additionalSuggestions\":[]}";
    private static final String OVERVIEW_SUMMARY = "{\"title\":\"진정성 있는 콘텐츠\",\"content\":\"반응이 좋아요.\",\"tag\":\"긍정\"}";

    private RecommendReport completedReport() {
        RecommendReport report = RecommendReport.builder()
                .id(7L)
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build();
        report.complete(SUMMARY, COMMENT_ANALYSIS, METRICS, OPTIMIZATION, OVERVIEW_SUMMARY);
        return report;
    }

    private PoolVideo poolVideo() {
        return PoolVideo.builder()
                .title("제목")
                .category(VideoCategory.EDUCATION)
                .channelPool(ChannelPool.builder().channelTitle("채널명").build())
                .publishedAt(LocalDateTime.now().minusDays(3))
                .build();
    }

    @Test
    void toOverview_mapsMetricsAndCommentAnalysis_withOverviewSummary() {
        ReportResDto.OverviewReport overview = converter.toOverview(completedReport());

        assertThat(overview.reportId()).isEqualTo(7L);
        assertThat(overview.view()).isEqualTo(1000L);
        assertThat(overview.viewChannelAvg()).isEqualTo(500.0);
        assertThat(overview.concept()).isEqualTo(80);
        assertThat(overview.seo()).isEqualTo(70);
        assertThat(overview.revisit()).isEqualTo(60); // Double 60.5 -> intValue
        assertThat(overview.summary()).isEqualTo(SUMMARY); // raw passthrough
        assertThat(overview.totalCommentCount()).isEqualTo(20L);
        assertThat(overview.positiveComment()).isEqualTo(10L);
        assertThat(overview.adviceComment()).isEqualTo(3L);
        assertThat(overview.positiveCommentPercent()).isEqualTo(50.0);
        // 요약은 별도 조회 API 없이 개요 응답에 함께 실려 나간다 (raw passthrough)
        assertThat(overview.overviewSummary()).isEqualTo(OVERVIEW_SUMMARY);
    }

    @Test
    void toOverview_overviewSummaryNull_whenGeneratedBeforeSummaryFeature() {
        RecommendReport old = RecommendReport.builder()
                .id(7L)
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build();
        old.complete(SUMMARY, COMMENT_ANALYSIS, METRICS, OPTIMIZATION, null);

        assertThat(converter.toOverview(old).overviewSummary()).isNull();
    }

    @Test
    void toAnalysis_retentionNull_optimizationPassthrough() {
        ReportResDto.AnalysisReport analysis = converter.toAnalysis(completedReport(), poolVideo());

        assertThat(analysis.reportId()).isEqualTo(7L);
        assertThat(analysis.retentionGraph()).isNull();
        assertThat(analysis.viewerRetentionAnalysis()).isNull();
        assertThat(analysis.algorithmOptimization()).isEqualTo(OPTIMIZATION); // raw passthrough
    }

    @Test
    void toCommentsByType_filtersByType_commentIdNull() {
        ReportResDto.getCommentsByType result =
                converter.toCommentsByType(completedReport(), CommentType.POSITIVE);

        assertThat(result.commentType()).isEqualTo(CommentType.POSITIVE);
        assertThat(result.commentList()).hasSize(1);
        assertThat(result.commentList().get(0).content()).isEqualTo("좋아요");
        assertThat(result.commentList().get(0).commentId()).isNull();
        assertThat(result.commentList().get(0).commentType()).isEqualTo(CommentType.POSITIVE);
    }
}
