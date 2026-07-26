package channeling.be.global.infrastructure.kafka.dto.consumer;

import channeling.be.domain.dashboard.domain.SuggestionType;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

/**
 * step=suggestions 의 result payload (camelCase).
 * projectedMetrics / tips 는 임의 JSON 구조라 JsonNode로 받아 jsonb로 그대로 저장한다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DashboardSuggestionsPayload(
        List<SuggestionItem> suggestions,
        String summaryMessage // "현재 채널 상황 정리" 종합 문단. 생성 실패 시 null (SITUATION_SUMMARY_SPEC.md)
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SuggestionItem(
            SuggestionType type,
            String title,
            String summary,
            JsonNode projectedMetrics, // [{label, value}, ...]
            String detailAnalysis,
            JsonNode tips              // ["팁1", "팁2", ...]
    ) {}
}
