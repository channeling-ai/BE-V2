package channeling.be.global.config;

import channeling.be.global.infrastructure.kafka.RecommendReportResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.DashboardResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.ReportResultRecoveryHandler;
import channeling.be.global.infrastructure.kafka.dto.consumer.RecommendReportResultMessage;
import channeling.be.global.infrastructure.kafka.dto.consumer.DashboardResultMessage;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.apache.kafka.common.header.Header;
import org.apache.kafka.common.serialization.ByteArraySerializer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.apache.kafka.common.serialization.StringSerializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaOperations;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.DeserializationException;
import org.springframework.kafka.support.serializer.ErrorHandlingDeserializer;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.messaging.converter.MessageConversionException;
import org.springframework.util.backoff.FixedBackOff;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

@Slf4j
@Configuration
public class KafkaConsumerConfig {

    // 발행 측(FastAPI)이 붙여 보내는 헤더 — 본문이 깨져도 남아 있어 역직렬화 실패 메시지의 주인을 알 수 있다.
    private static final String HEADER_TASK_ID = "task_id";
    private static final String HEADER_STEP = "step";

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ConsumerFactory<String, ReportResultMessage> reportResultConsumerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "channeling-be-report-result");
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        // 역직렬화 실패(poison pill)를 ErrorHandlingDeserializer로 감싼다.
        //  감싸지 않으면 깨진 메시지 하나가 poll() 단계에서 계속 실패해 오프셋이 멈추고, 같은 파티션의 정상 메시지까지 막힌다.
        //  감싸면 값이 null로 오고 예외는 헤더에 실려, 에러 핸들러 → DLT 경로를 정상적으로 탄다.
        ErrorHandlingDeserializer<String> keyDeserializer =
                new ErrorHandlingDeserializer<>(new StringDeserializer());
        ErrorHandlingDeserializer<ReportResultMessage> valueDeserializer =
                new ErrorHandlingDeserializer<>(new JsonDeserializer<>(ReportResultMessage.class, false));

        return new DefaultKafkaConsumerFactory<>(config, keyDeserializer, valueDeserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ReportResultMessage> reportResultListenerContainerFactory(
            KafkaTemplate<String, Object> kafkaTemplate,
            ProducerFactory<String, Object> producerFactory,
            ReportResultRecoveryHandler recoveryHandler) {

        ConcurrentKafkaListenerContainerFactory<String, ReportResultMessage> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(reportResultConsumerFactory());
        factory.setCommonErrorHandler(errorHandler(kafkaTemplate, rawBytesTemplate(producerFactory), recoveryHandler));
        return factory;
    }

    @Bean
    public ConsumerFactory<String, RecommendReportResultMessage> recommendReportResultConsumerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "channeling-be-recommend-report-result");
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        JsonDeserializer<RecommendReportResultMessage> deserializer =
                new JsonDeserializer<>(RecommendReportResultMessage.class, false);

        return new DefaultKafkaConsumerFactory<>(config, new StringDeserializer(), deserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, RecommendReportResultMessage> recommendReportResultListenerContainerFactory(
            KafkaTemplate<String, Object> kafkaTemplate,
            RecommendReportResultRecoveryHandler recoveryHandler) {

        ConcurrentKafkaListenerContainerFactory<String, RecommendReportResultMessage> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(recommendReportResultConsumerFactory());
        factory.setCommonErrorHandler(recommendErrorHandler(kafkaTemplate, recoveryHandler));
        return factory;
    }

    // DLT 목적지를 KafkaTopicConfig가 선언한 "{topic}.DLT"로 지정한다.
    //  spring-kafka 기본 목적지는 "{topic}-dlt"라, 선언한 토픽은 비고 실패 메시지는 auto-create된 다른 토픽에 쌓였다.
    //  .DLT 토픽은 원 토픽과 같은 partitions로 선언돼 있어 원 파티션 번호를 그대로 쓴다.
    static TopicPartition dotDltDestination(ConsumerRecord<?, ?> record, Exception ex) {
        return new TopicPartition(record.topic() + ".DLT", record.partition());
    }

    // 역직렬화 실패 메시지는 DLT로 원본 byte[]가 넘어온다. 기본 템플릿(JsonSerializer)으로 보내면
    //  base64 JSON 문자열로 바뀌어 원본을 잃으므로, byte[]는 ByteArraySerializer 템플릿으로 그대로 보낸다.
    //  DeadLetterPublishingRecoverer는 템플릿끼리 트랜잭션 설정이 같아야 해서, 기본 프로듀서처럼 트랜잭션을 켜고 접두사만 나눈다.
    private KafkaTemplate<String, byte[]> rawBytesTemplate(ProducerFactory<String, Object> producerFactory) {
        DefaultKafkaProducerFactory<String, byte[]> factory = new DefaultKafkaProducerFactory<>(
                producerFactory.getConfigurationProperties(), new StringSerializer(), new ByteArraySerializer());
        if (producerFactory.transactionCapable()) {
            factory.setTransactionIdPrefix("channeling-be-dlt-tx-");
        }
        return new KafkaTemplate<>(factory);
    }

    private CommonErrorHandler errorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            KafkaTemplate<String, byte[]> rawBytesTemplate,
            ReportResultRecoveryHandler recoveryHandler) {

        Map<Class<?>, KafkaOperations<?, ?>> templates = new LinkedHashMap<>();
        templates.put(byte[].class, rawBytesTemplate);   // 역직렬화 실패: 원본 바이트 그대로
        templates.put(Object.class, kafkaTemplate);      // 처리 실패: 역직렬화된 값을 JSON으로
        DeadLetterPublishingRecoverer dltRecoverer =
                new DeadLetterPublishingRecoverer(templates, KafkaConsumerConfig::dotDltDestination);

        DefaultErrorHandler handler = new DefaultErrorHandler((record, ex) -> {
            dltRecoverer.accept(record, ex);
            if (record.value() instanceof ReportResultMessage message) {
                recoveryHandler.recover(message);                  // 처리 실패: 값이 온전하니 그대로 종결
            } else {
                terminateFromHeaders(record, recoveryHandler);     // 역직렬화 실패: 헤더의 taskId·step으로 종결
            }
        }, new FixedBackOff(1000L, 3L));   // 처리 실패는 1초 간격으로 3회 재시도한 뒤 격리

        // 재시도해도 소용없는 영구 실패(역직렬화·변환)는 바로 격리해 파티션 지연을 막는다
        handler.addNotRetryableExceptions(
                DeserializationException.class,
                MessageConversionException.class
        );

        handler.setRetryListeners((record, ex, deliveryAttempt) ->
                log.warn("Kafka 재시도 - {}번째 시도, 원인: {}", deliveryAttempt, ex.getMessage())
        );

        return handler;
    }

    // 값이 null(역직렬화 실패)이어도 헤더의 taskId·step으로 그 사용자의 Task를 바로 종결한다.
    //  헤더가 없으면(구버전 발행 측 등) 로그만 남기고, 종결은 시간 기반 리퍼에 맡긴다.
    private void terminateFromHeaders(ConsumerRecord<?, ?> record, ReportResultRecoveryHandler recoveryHandler) {
        Long taskId = readLongHeader(record, HEADER_TASK_ID);
        String step = readStringHeader(record, HEADER_STEP);
        if (taskId != null && step != null) {
            recoveryHandler.terminate(taskId, step);
        } else {
            log.error("역직렬화 실패 + 헤더 부족으로 즉시 종결 불가 → 리퍼로 이월. topic={}, partition={}, offset={}",
                    record.topic(), record.partition(), record.offset());
        }
    }

    private Long readLongHeader(ConsumerRecord<?, ?> record, String key) {
        String raw = readStringHeader(record, key);
        if (raw == null) return null;
        try {
            return Long.parseLong(raw.trim());
        } catch (NumberFormatException e) {
            log.warn("헤더 파싱 실패 - key={}, value={}", key, raw);
            return null;
        }
    }

    private String readStringHeader(ConsumerRecord<?, ?> record, String key) {
        Header header = record.headers().lastHeader(key);
        if (header == null || header.value() == null) return null;
        return new String(header.value(), StandardCharsets.UTF_8);
    }

    private CommonErrorHandler recommendErrorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            RecommendReportResultRecoveryHandler recoveryHandler) {

        DeadLetterPublishingRecoverer dltRecoverer = new DeadLetterPublishingRecoverer(kafkaTemplate);

        DefaultErrorHandler handler = new DefaultErrorHandler((record, ex) -> {
            dltRecoverer.accept(record, ex);
            if (record.value() instanceof RecommendReportResultMessage message) {
                recoveryHandler.recover(message);
            }
        }, new FixedBackOff(0L, 3L));

        handler.setRetryListeners((record, ex, deliveryAttempt) ->
                log.warn("추천 리포트 Kafka 재시도 - {}번째 시도, 원인: {}", deliveryAttempt, ex.getMessage())
        );

        return handler;
    }


    // ── dashboard-result-v3 ────────────────────────────────────────────────
    @Bean
    public ConsumerFactory<String, DashboardResultMessage> dashboardResultConsumerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "channeling-be-dashboard-result");
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        JsonDeserializer<DashboardResultMessage> deserializer =
                new JsonDeserializer<>(DashboardResultMessage.class, false);

        return new DefaultKafkaConsumerFactory<>(config, new StringDeserializer(), deserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, DashboardResultMessage> dashboardResultListenerContainerFactory(
            KafkaTemplate<String, Object> kafkaTemplate,
            DashboardResultRecoveryHandler recoveryHandler) {

        ConcurrentKafkaListenerContainerFactory<String, DashboardResultMessage> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(dashboardResultConsumerFactory());
        factory.setCommonErrorHandler(dashboardErrorHandler(kafkaTemplate, recoveryHandler));
        return factory;
    }

    private CommonErrorHandler dashboardErrorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            DashboardResultRecoveryHandler recoveryHandler) {

        DeadLetterPublishingRecoverer dltRecoverer = new DeadLetterPublishingRecoverer(kafkaTemplate, KafkaConsumerConfig::dotDltDestination);

        DefaultErrorHandler handler = new DefaultErrorHandler((record, ex) -> {
            dltRecoverer.accept(record, ex);
            if (record.value() instanceof DashboardResultMessage message) {
                recoveryHandler.recover(message);
            }
        }, new FixedBackOff(0L, 3L));

        handler.setRetryListeners((record, ex, deliveryAttempt) ->
                log.warn("[Dashboard] Kafka 재시도 - {}번째 시도, 원인: {}", deliveryAttempt, ex.getMessage())
        );

        return handler;
    }
}
