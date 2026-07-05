package channeling.be.global.infrastructure.kafka.dto.producer;

import com.fasterxml.jackson.annotation.JsonProperty;

// Spring → FastAPI Kafka 요청 메시지 (recommend-report-topic-v2)
// 토큰 없음 — 외부 영상 대상, 공개 데이터만 사용
public record RecommendReportKafkaMessage(
        @JsonProperty("recommend_report_id") Long recommendReportId,
        @JsonProperty("youtube_video_id")    String youtubeVideoId,
        @JsonProperty("user_id")             Long userId
) {}
