package channeling.be.global.infrastructure.kafka.dto.producer;

// Spring 내부 이벤트 - 트랜잭션 커밋 후 Kafka 발행 트리거
public record ReportKafkaEvent(
        Long taskId,
        Long reportId,
        String googleAccessToken,
        Long userId,
        String startDate,
        String endDate,
        Long previousReportId
) {
}
