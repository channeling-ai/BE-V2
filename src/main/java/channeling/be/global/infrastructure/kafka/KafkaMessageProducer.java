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
        eventPublisher.publishEvent(ReportKafkaEvent.builder()
                .taskId(command.taskId())
                .reportId(command.reportId())
                .googleAccessToken(command.googleAccessToken())
                .userId(command.userId())
                .startDate(command.startDate().toString())
                .endDate(command.endDate().toString())
                .previousReportId(command.previousReportId())
                .build());
    }
}
