package channeling.be.global.infrastructure.kafka.dto.producer;

import com.fasterxml.jackson.annotation.JsonProperty;

// Spring → FastAPI Kafka 요청 메시지 (dashboard-topic-v2)
// 계산 입력값은 안 보냄 — FastAPI가 channel_id로 DB/YouTube에서 전부 수집한다.
public record DashboardKafkaMessage(
        @JsonProperty("channel_id")          Long channelId,
        @JsonProperty("dashboard_date")      String dashboardDate, // KST 기준일 (yyyy-MM-dd)
        @JsonProperty("google_access_token") String googleAccessToken
) {}
