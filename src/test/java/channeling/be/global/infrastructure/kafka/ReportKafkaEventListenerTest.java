package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.report.domain.ReportStep;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportKafkaEvent;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportKafkaMessage;
import channeling.be.global.infrastructure.redis.RedisUtil;
import org.apache.kafka.clients.admin.NewTopic;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.util.function.Consumer;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportKafkaEventListenerTest {

    @InjectMocks
    private ReportKafkaEventListener listener;

    @Mock
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private RedisUtil redisUtil;

    @Mock
    private NewTopic overviewTopic;

    @Mock
    private NewTopic analysisTopic;

    @Mock
    private TransactionTemplate transactionTemplate;

    @BeforeEach
    void setUp() {
        lenient().when(overviewTopic.name()).thenReturn("overview-topic-v2");
        lenient().when(analysisTopic.name()).thenReturn("analysis-topic-v2");
        lenient().doAnswer(inv -> {
            Consumer<?> consumer = inv.getArgument(0);
            consumer.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    private ReportKafkaEvent buildEvent(Long taskId, Long reportId, LocalDate startDate, LocalDate endDate, Long previousReportId) {
        return new ReportKafkaEvent(taskId, reportId, "token", 99L, startDate, endDate, previousReportId);
    }

    @Test
    @DisplayName("이벤트 수신 시 overview/analysis 두 메시지를 Kafka로 발행한다")
    void handleReportKafkaEvent_sendsBothMessages() {
        ReportKafkaEvent event = buildEvent(10L, 1L, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31), null);

        KafkaOperations<String, Object> ops = mock(KafkaOperations.class);
        given(kafkaTemplate.executeInTransaction(any(KafkaOperations.OperationsCallback.class))).willAnswer(inv -> {
            KafkaOperations.OperationsCallback<String, Object, ?> callback = inv.getArgument(0);
            return callback.doInOperations(ops);
        });

        listener.handleReportKafkaEvent(event);

        ArgumentCaptor<ReportKafkaMessage> captor = ArgumentCaptor.forClass(ReportKafkaMessage.class);
        verify(ops, times(2)).send(any(String.class), captor.capture());
        List<ReportStep> steps = captor.getAllValues().stream().map(ReportKafkaMessage::step).toList();
        assertThat(steps).containsExactlyInAnyOrder(ReportStep.OVERVIEW, ReportStep.ANALYSIS);
    }

    @Test
    @DisplayName("메시지에 startDate, endDate, previousReportId가 포함된다")
    void handleReportKafkaEvent_messageContainsDateFields() {
        ReportKafkaEvent event = buildEvent(10L, 1L, LocalDate.of(2024, 1, 1), LocalDate.of(2024, 1, 31), 5L);

        KafkaOperations<String, Object> ops = mock(KafkaOperations.class);
        given(kafkaTemplate.executeInTransaction(any(KafkaOperations.OperationsCallback.class))).willAnswer(inv -> {
            KafkaOperations.OperationsCallback<String, Object, ?> callback = inv.getArgument(0);
            return callback.doInOperations(ops);
        });

        listener.handleReportKafkaEvent(event);

        ArgumentCaptor<ReportKafkaMessage> captor = ArgumentCaptor.forClass(ReportKafkaMessage.class);
        verify(ops, times(2)).send(any(String.class), captor.capture());
        ReportKafkaMessage overviewMsg = captor.getAllValues().get(0);
        assertThat(overviewMsg.startDate()).isEqualTo("2024-01-01");
        assertThat(overviewMsg.endDate()).isEqualTo("2024-01-31");
        assertThat(overviewMsg.previousReportId()).isEqualTo(5L);
        assertThat(overviewMsg.step()).isEqualTo(ReportStep.OVERVIEW);
    }

    @Test
    @DisplayName("Kafka 발행 실패 시 overview/analysis 모두 FAILED 처리된다")
    void handleReportKafkaEvent_kafkaFails_setsFailedStatus() {
        ReportKafkaEvent event = buildEvent(10L, 1L, null, null, null);
        given(kafkaTemplate.executeInTransaction(any(KafkaOperations.OperationsCallback.class))).willThrow(new RuntimeException("kafka down"));

        listener.handleReportKafkaEvent(event);

        verify(taskRepository).failOverviewStatus(10L);
        verify(taskRepository).failAnalysisStatus(10L);
        verify(redisUtil).publishFailure(eq(99L), eq("overview"), eq(1L));
        verify(redisUtil).publishFailure(eq(99L), eq("analysis"), eq(1L));
    }
}
