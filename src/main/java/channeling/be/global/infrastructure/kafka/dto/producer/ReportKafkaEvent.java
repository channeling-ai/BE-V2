package channeling.be.global.infrastructure.kafka.dto.producer;

import lombok.Builder;
import lombok.Getter;

// Spring 내부 이벤트 - 트랜잭션 커밋 후 Kafka 발행 트리거
@Getter
@Builder
public class ReportKafkaEvent {
    private final Long taskId;
    private final Long reportId;
    private final String googleAccessToken;
    private final Long userId;
    private final String startDate;
    private final String endDate;
    private final Long previousReportId;
}
