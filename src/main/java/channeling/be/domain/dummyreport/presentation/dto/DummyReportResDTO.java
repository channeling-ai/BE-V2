package channeling.be.domain.dummyreport.presentation.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

public class DummyReportResDTO {

    /** 결과가 어디서 왔는지 — 캐시 적중률 관찰용. 응답 shape은 출처와 무관하게 동일하다. */
    public enum Source {
        /** 추천 리포트 테이블에 이미 있던 결과 (LLM 0회, 최고 품질) */
        RECOMMEND,
        /** 더미 Redis 캐시 적중 (LLM 0회) */
        CACHE,
        /** 이번 요청에서 FastAPI가 생성 */
        GENERATED
    }

    /**
     * 추천 리포트와 동일한 4개 blob 구조.
     * 두 출처(추천 테이블 jsonb / FastAPI 응답)가 같은 shape이므로 파싱 없이 JsonNode로 그대로 통과시킨다.
     */
    public record Result(
            String youtubeVideoId,
            Source source,
            JsonNode summary,
            @JsonProperty("comment_analysis")
            JsonNode commentAnalysis,
            JsonNode metrics,
            @JsonProperty("algorithm_optimization")
            JsonNode algorithmOptimization
    ) {
        public Result withSource(Source source) {
            return new Result(youtubeVideoId, source, summary, commentAnalysis, metrics, algorithmOptimization);
        }
    }
}
