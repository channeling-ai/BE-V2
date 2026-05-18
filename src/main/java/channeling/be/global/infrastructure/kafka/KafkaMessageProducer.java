package channeling.be.global.infrastructure.kafka;

import channeling.be.global.infrastructure.kafka.dto.producer.ReportKafkaEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KafkaMessageProducer {

    private final ApplicationEventPublisher eventPublisher;

    public void sendReportMessagesAfterCommit(Long taskId, Long reportId, String googleAccessToken, Long userId) {
        eventPublisher.publishEvent(new ReportKafkaEvent(taskId, reportId, googleAccessToken, userId, null, null, null));
    }
}
