package channeling.be.domain.report.presentation;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.dummy.presentation.dto.DummyReportConverter;
import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;
import channeling.be.domain.dummy.presentation.dto.DummyReportSection;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.presentation.dto.RecommendReportConverter;
import channeling.be.domain.video.domain.VideoType;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 프론트로 나가는 응답 키를 고정하는 회귀 테스트.
 * 내부 계약(Kafka/LLM)은 snake_case를 쓰는 곳이 있어, 이후 리팩토링에서 그 규칙이
 * 프론트 응답까지 새어 나오는 것을 막는 것이 목적이다.
 * 추천 경로와 체험(더미) 경로는 같은 섹션에 대해 같은 키 집합을 내야 한다.
 */
class ReportResponseKeyContractTest {

    /** 기본 리포트의 기존 계약이라 유지 중인 camelCase 위반. 별도 이슈로 정리 예정. */
    private static final Set<String> ALLOWED_NON_CAMEL = Set.of("ChannelName");

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private final RecommendReportConverter recommendConverter =
            new RecommendReportConverter(new ReportBlobConverter(objectMapper));
    private final DummyReportConverter dummyConverter =
            new DummyReportConverter(new ReportBlobConverter(objectMapper));

    // LLM/Kafka가 내려주는 원본 형태 — 최상위 snake, 중첩 camel이 섞여 있다
    private static final String METRICS = """
            {"view":1000,"view_channel_avg":500.0,"like_count":100,"like_channel_avg":50.0,
             "comment_count":20,"comment_channel_avg":10.0,"concept":80,"seo":70,"revisit":60.5}""";
    private static final String COMMENT_ANALYSIS = """
            {"total_comment_count":20,"positive_count":10,"negative_count":2,"neutral_count":5,"advice_count":3,
             "positive_pct":50.0,"negative_pct":10.0,"neutral_pct":25.0,"advice_pct":15.0,
             "representative_comments":[
               {"category":"positive","content":"좋아요","author":"a","published_at":"2024","like_count":5},
               {"category":"advice","content":"이렇게 해봐","author":"b","published_at":"2024","like_count":3}]}""";
    private static final String SUMMARY = """
            [{"time":"0:00","title":"intro","content":"..."}]""";
    private static final String OPTIMIZATION = """
            {"categoryList":[],"additionalSuggestions":[]}""";
    private static final String OVERVIEW_SUMMARY = """
            {"title":"진정성 있는 콘텐츠","content":"반응이 좋아요.","tag":"긍정"}""";

    private RecommendReport recommendReport() {
        RecommendReport report = RecommendReport.builder()
                .id(7L)
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build();
        report.complete(SUMMARY, COMMENT_ANALYSIS, METRICS, OPTIMIZATION, OVERVIEW_SUMMARY);
        return report;
    }

    private DummyReportResDTO.Result dummyResult() {
        return new DummyReportResDTO.Result(
                "yt1", DummyReportResDTO.Source.GENERATED,
                new DummyReportResDTO.VideoInfo("제목", "https://img", VideoType.LONG,
                        LocalDateTime.of(2026, 1, 1, 0, 0), "채널명", LocalDateTime.of(2026, 7, 26, 0, 0)),
                readTree(SUMMARY), readTree(COMMENT_ANALYSIS), readTree(METRICS),
                readTree(OPTIMIZATION), readTree(OVERVIEW_SUMMARY));
    }

    @Test
    void overview_hasNoSnakeCaseKeys_anywhere() {
        assertNoSnakeCase(recommendConverter.toOverview(recommendReport()));
    }

    /**
     * keysOf가 원시 통과 blob 내부까지 실제로 훑고 있는지 검증한다.
     * 이게 깨지면 위의 snake 검사들이 조용히 무력해진다 (검사할 키가 없어 무조건 통과).
     */
    @Test
    void keyCollection_reachesInsideRawPassthroughBlobs() {
        Set<String> keys = keysOf(recommendConverter.toOverview(recommendReport()));

        assertThat(keys).contains(
                "totalCommentCount",        // DTO 필드
                "time", "title", "content", // summary blob 내부
                "publishedAt", "likeCount", // commentSummary blob 내부 (BE 재직렬화로 camel화됨)
                "tag");                     // overviewSummary blob 내부
    }

    @Test
    void analysis_hasNoSnakeCaseKeys_anywhere() {
        assertNoSnakeCase(recommendConverter.toAnalysis(recommendReport(), null));
    }

    @Test
    void comments_hasNoSnakeCaseKeys_anywhere() {
        assertNoSnakeCase(recommendConverter.toCommentsByType(recommendReport(), CommentType.POSITIVE));
    }

    @Test
    void videoInfo_onlyKnownNonCamelKeyIsChannelName() {
        // ChannelName은 기본 리포트 계약을 그대로 따른 것이다. 이 테스트가 깨지면 프론트 동시 수정이 필요하다.
        assertThat(keysOf(dummyResult().video())).contains("ChannelName");
        assertNoSnakeCase(dummyResult().video());
    }

    @Test
    void recommendAndDummy_produceIdenticalKeySets_perSection() {
        RecommendReport report = recommendReport();
        DummyReportResDTO.Result dummy = dummyResult();

        assertThat(keysOf(dummyConverter.toSection(dummy, DummyReportSection.OVERVIEW, null)))
                .isEqualTo(keysOf(recommendConverter.toOverview(report)));
        assertThat(keysOf(dummyConverter.toSection(dummy, DummyReportSection.ANALYSIS, null)))
                .isEqualTo(keysOf(recommendConverter.toAnalysis(report, null)));
        assertThat(keysOf(dummyConverter.toSection(dummy, DummyReportSection.COMMENTS, CommentType.POSITIVE)))
                .isEqualTo(keysOf(recommendConverter.toCommentsByType(report, CommentType.POSITIVE)));
    }

    @Test
    void dummyResult_snakeKeysAreCacheOnly_notPartOfAnySectionResponse() {
        // Result 자체는 Redis 캐시 직렬화용이라 snake 키를 쓴다 (계약 아님)
        assertThat(keysOf(dummyResult())).contains("comment_analysis", "algorithm_optimization", "overview_summary");
        // 컨트롤러가 실제로 반환하는 섹션 응답에는 새어 나오지 않는다
        assertNoSnakeCase(dummyConverter.toSection(dummyResult(), DummyReportSection.OVERVIEW, null));
    }

    private void assertNoSnakeCase(Object response) {
        assertThat(keysOf(response))
                .filteredOn(key -> !ALLOWED_NON_CAMEL.contains(key))
                .allSatisfy(key -> assertThat(key).doesNotContain("_"));
    }

    /**
     * 원시 통과(@JsonRawValue) blob 내부까지 포함해 응답에 나타나는 모든 JSON 키를 모은다.
     * valueToTree는 @JsonRawValue를 무시하고 blob을 문자열 노드로 만들어 내부를 못 보므로,
     * 실제 응답과 동일하게 직렬화한 뒤 다시 파싱한다.
     */
    private Set<String> keysOf(Object response) {
        Set<String> keys = new LinkedHashSet<>();
        collectKeys(readTree(write(response)), keys);
        return keys;
    }

    private String write(Object response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private void collectKeys(JsonNode node, Set<String> keys) {
        if (node.isObject()) {
            for (Map.Entry<String, JsonNode> field : node.properties()) {
                keys.add(field.getKey());
                collectKeys(field.getValue(), keys);
            }
        } else if (node.isArray()) {
            node.forEach(element -> collectKeys(element, keys));
        }
    }

    private JsonNode readTree(String json) {
        try {
            return objectMapper.readTree(json);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
