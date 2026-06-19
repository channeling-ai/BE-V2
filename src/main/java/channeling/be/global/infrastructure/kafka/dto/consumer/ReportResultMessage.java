package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

// FastAPI → Spring Kafka 결과 메시지 (report-result-v3 토픽)
public record ReportResultMessage(
        @JsonProperty("is_success")
        boolean success,

        @JsonProperty("task_id")
        Long taskId,

        @JsonProperty("report_id")
        Long reportId,

        String step,

        JsonNode result
) {}
