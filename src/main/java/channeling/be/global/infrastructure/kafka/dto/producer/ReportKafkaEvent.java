package channeling.be.global.infrastructure.kafka.dto.producer;

import java.time.LocalDate;

// Spring 내부 이벤트 - 트랜잭션 커밋 후 Kafka 발행 트리거
public record ReportKafkaEvent(
        Long taskId,
        Long reportId,
        String googleAccessToken,
        Long userId,
        LocalDate startDate,
        LocalDate endDate,
        Long previousReportId
) {
}
