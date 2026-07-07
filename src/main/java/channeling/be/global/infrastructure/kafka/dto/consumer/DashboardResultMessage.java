package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

/**
 * FastAPI → Spring 결과 메시지 (dashboard-result-v3).
 * step으로 점수/제안을 분리 발행 — 각 메시지가 독립 트랜잭션으로 처리된다.
 * dashboard_date는 String으로 받고 소비 시 LocalDate로 파싱 (컨슈머 JsonDeserializer가 jsr310 미보장).
 */
public record DashboardResultMessage(
        @JsonProperty("is_success")     boolean success,
        String step,                    // "scores" | "suggestions"
        @JsonProperty("channel_id")     Long channelId,
        @JsonProperty("dashboard_date") String dashboardDate, // yyyy-MM-dd (KST)
        JsonNode result
) {}
