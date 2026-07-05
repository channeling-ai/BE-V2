package channeling.be.global.infrastructure.kafka.dto.producer;

// Spring 내부 이벤트 - 트랜잭션 커밋 후 추천 리포트 Kafka 발행 트리거
public record RecommendReportKafkaEvent(
        Long recommendReportId,
        String youtubeVideoId,
        Long userId
) {
}
