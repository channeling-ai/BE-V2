package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

// FastAPI → Spring Kafka 추천 리포트 결과 메시지 (recommend-report-result-v2 토픽)
public record RecommendReportResultMessage(
        @JsonProperty("is_success")
        boolean success,

        @JsonProperty("recommend_report_id")
        Long recommendReportId,

        @JsonProperty("user_id")
        Long userId,

        JsonNode result
) {}
