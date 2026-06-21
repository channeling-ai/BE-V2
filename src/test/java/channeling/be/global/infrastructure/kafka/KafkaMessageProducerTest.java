package channeling.be.global.infrastructure.kafka;

import channeling.be.global.infrastructure.kafka.dto.producer.ReportKafkaEvent;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportPublishCommand;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class KafkaMessageProducerTest {

    @InjectMocks
    private KafkaMessageProducer producer;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Test
    @DisplayName("ReportPublishCommand의 모든 필드가 ReportKafkaEvent에 올바르게 매핑된다")
    void sendReportMessagesAfterCommit_mapsAllFields() {
        ReportPublishCommand command = new ReportPublishCommand(
                10L, 1L, "access-token", 99L,
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), 5L
        );

        producer.sendReportMessagesAfterCommit(command);

        ArgumentCaptor<ReportKafkaEvent> captor = ArgumentCaptor.forClass(ReportKafkaEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());

        ReportKafkaEvent event = captor.getValue();
        assertThat(event.taskId()).isEqualTo(10L);
        assertThat(event.reportId()).isEqualTo(1L);
        assertThat(event.googleAccessToken()).isEqualTo("access-token");
        assertThat(event.userId()).isEqualTo(99L);
        assertThat(event.startDate()).isEqualTo(LocalDate.of(2026, 3, 1));
        assertThat(event.endDate()).isEqualTo(LocalDate.of(2026, 4, 1));
        assertThat(event.previousReportId()).isEqualTo(5L);
    }

    @Test
    @DisplayName("previousReportId가 null이면 이벤트에도 null로 전달된다")
    void sendReportMessagesAfterCommit_nullPreviousReportId() {
        ReportPublishCommand command = new ReportPublishCommand(
                10L, 1L, "access-token", 99L,
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 4, 1), null
        );

        producer.sendReportMessagesAfterCommit(command);

        ArgumentCaptor<ReportKafkaEvent> captor = ArgumentCaptor.forClass(ReportKafkaEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());

        assertThat(captor.getValue().previousReportId()).isNull();
    }
}
