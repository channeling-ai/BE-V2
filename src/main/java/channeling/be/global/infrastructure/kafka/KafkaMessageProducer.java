package channeling.be.global.infrastructure.kafka;

import channeling.be.global.infrastructure.kafka.dto.producer.ReportKafkaEvent;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportPublishCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class KafkaMessageProducer {

    private final ApplicationEventPublisher eventPublisher;

    public void sendReportMessagesAfterCommit(ReportPublishCommand command) {
        eventPublisher.publishEvent(new ReportKafkaEvent(
                command.taskId(),
                command.reportId(),
                command.googleAccessToken(),
                command.userId(),
                command.startDate().toString(),
                command.endDate().toString(),
                command.previousReportId()));
    }
}
