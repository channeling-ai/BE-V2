package channeling.be.global.config;

import channeling.be.global.infrastructure.kafka.DashboardResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.RecommendReportResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.ReportResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.Producer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.ByteArrayDeserializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.header.internals.RecordHeader;
import org.apache.kafka.common.serialization.StringSerializer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.kafka.annotation.EnableKafka;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.config.KafkaListenerEndpointRegistry;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.ContainerTestUtils;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/**
 * 실제 운영 설정(KafkaConsumerConfig·KafkaProducerConfig)으로 띄운 리스너 컨테이너에
 * 정상 메시지와 깨진 메시지(poison pill)를 흘려, 격리와 그 뒤 처리 재개를 확인한다.
 */
@SpringJUnitConfig(ReportResultPoisonPillTest.TestConfig.class)
@EmbeddedKafka(
        partitions = 1,
        topics = {ReportResultPoisonPillTest.TOPIC, ReportResultPoisonPillTest.TOPIC + ".DLT"},
        brokerProperties = {
                "transaction.state.log.replication.factor=1",
                "transaction.state.log.min.isr=1"
        }
)
@TestPropertySource(properties = "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}")
class ReportResultPoisonPillTest {

    static final String TOPIC = "report-result-test";

    @Configuration
    @EnableKafka
    @Import({KafkaConsumerConfig.class, KafkaProducerConfig.class})
    static class TestConfig {
        @Bean
        RecordingListener recordingListener() {
            return new RecordingListener();
        }
    }

    static class RecordingListener {
        final BlockingQueue<ReportResultMessage> received = new LinkedBlockingQueue<>();

        @KafkaListener(id = "poison-pill-test", topics = TOPIC, groupId = "poison-pill-test",
                containerFactory = "reportResultListenerContainerFactory")
        void consume(ReportResultMessage message) {
            received.add(message);
        }
    }

    @MockitoBean
    ReportResultRecoveryHandler recoveryHandler;
    @MockitoBean
    RecommendReportResultRecoveryHandler recommendRecoveryHandler;
    @MockitoBean
    DashboardResultRecoveryHandler dashboardRecoveryHandler;

    @Autowired
    EmbeddedKafkaBroker broker;
    @Autowired
    RecordingListener listener;
    @Autowired
    KafkaListenerEndpointRegistry registry;

    private Producer<String, String> producer;

    @BeforeEach
    void setUp() {
        ContainerTestUtils.waitForAssignment(registry.getListenerContainer("poison-pill-test"), 1);
        Map<String, Object> props = KafkaTestUtils.producerProps(broker);
        producer = new KafkaProducer<>(props, new StringSerializer(), new StringSerializer());
    }

    @AfterEach
    void tearDown() {
        producer.close();
    }

    private void send(String json) throws Exception {
        producer.send(new ProducerRecord<>(TOPIC, "key", json)).get(10, TimeUnit.SECONDS);
    }

    private static String validJson(long taskId) {
        return """
                {"is_success":true,"task_id":%d,"report_id":1,"step":"overview","result":{}}
                """.formatted(taskId).trim();
    }

    @Test
    @DisplayName("정상 메시지는 리스너가 받는다")
    void validMessageIsConsumed() throws Exception {
        send(validJson(1L));

        ReportResultMessage message = listener.received.poll(15, TimeUnit.SECONDS);
        assertThat(message).isNotNull();
        assertThat(message.taskId()).isEqualTo(1L);
    }

    @Test
    @DisplayName("깨진 메시지는 원본 그대로 .DLT로 격리되고, 뒤따르는 정상 메시지는 처리된다")
    void poisonPillIsIsolatedAndNextMessageIsConsumed() throws Exception {
        String broken = "{not-json";
        send(broken);
        send(validJson(2L));

        ReportResultMessage next = listener.received.poll(15, TimeUnit.SECONDS);
        assertThat(next).isNotNull();
        assertThat(next.taskId()).isEqualTo(2L);

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("dlt-reader", "false", broker);
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        try (Consumer<String, byte[]> dltConsumer = new DefaultKafkaConsumerFactory<>(
                consumerProps, new StringDeserializer(), new ByteArrayDeserializer()).createConsumer()) {
            broker.consumeFromAnEmbeddedTopic(dltConsumer, TOPIC + ".DLT");
            ConsumerRecord<String, byte[]> dlt =
                    KafkaTestUtils.getSingleRecord(dltConsumer, TOPIC + ".DLT", Duration.ofSeconds(15));

            assertThat(new String(dlt.value(), StandardCharsets.UTF_8)).isEqualTo(broken);
            assertThat(dlt.headers().lastHeader("kafka_dlt-exception-fqcn")).isNotNull();
        }

        // 값이 없으니 본문 기반 복구(recover)는 호출되지 않는다
        verify(recoveryHandler, never()).recover(any());
    }

    @Test
    @DisplayName("깨진 메시지에 task_id·step 헤더가 있으면 그 Task를 바로 종결한다")
    void poisonPillWithHeadersTerminatesTask() throws Exception {
        ProducerRecord<String, String> record = new ProducerRecord<>(TOPIC, "key", "{broken");
        record.headers().add(new RecordHeader("task_id", "77".getBytes(StandardCharsets.UTF_8)));
        record.headers().add(new RecordHeader("step", "analysis".getBytes(StandardCharsets.UTF_8)));
        producer.send(record).get(10, TimeUnit.SECONDS);

        verify(recoveryHandler, timeout(15_000)).terminate(77L, "analysis");
        verify(recoveryHandler, never()).recover(any());
    }

    @Test
    @DisplayName("헤더가 없는 깨진 메시지는 종결하지 않고 리퍼로 넘긴다")
    void poisonPillWithoutHeadersIsLeftToReaper() throws Exception {
        send("{broken-no-header");
        send(validJson(3L));

        // 뒤 메시지가 처리됐다면 앞의 깨진 메시지도 에러 핸들러를 이미 지났다
        ReportResultMessage next = listener.received.poll(15, TimeUnit.SECONDS);
        assertThat(next).isNotNull();
        assertThat(next.taskId()).isEqualTo(3L);
        verify(recoveryHandler, never()).terminate(any(), any());
    }
}
