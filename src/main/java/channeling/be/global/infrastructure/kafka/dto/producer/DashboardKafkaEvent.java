package channeling.be.global.infrastructure.kafka.dto.producer;

import java.time.LocalDate;

// Spring 내부 이벤트 - 트랜잭션 커밋 후 dashboard-topic-v2 발행 트리거
public record DashboardKafkaEvent(
        Long channelId,
        LocalDate dashboardDate,
        String googleAccessToken
) {
}
