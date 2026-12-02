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
import org.apache.kafka.common.serialization.StringDeserializer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.core.DefaultKafkaConsumerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.serializer.JsonDeserializer;
import org.springframework.util.backoff.FixedBackOff;

import java.util.HashMap;
import java.util.Map;

@Slf4j
@Configuration
public class KafkaConsumerConfig {

    @Value("${spring.kafka.bootstrap-servers}")
    private String bootstrapServers;

    @Bean
    public ConsumerFactory<String, ReportResultMessage> reportResultConsumerFactory() {
        Map<String, Object> config = new HashMap<>();
        config.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, bootstrapServers);
        config.put(ConsumerConfig.GROUP_ID_CONFIG, "channeling-be-report-result");
        config.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        config.put(ConsumerConfig.ENABLE_AUTO_COMMIT_CONFIG, false);

        JsonDeserializer<ReportResultMessage> deserializer =
                new JsonDeserializer<>(ReportResultMessage.class, false);

        return new DefaultKafkaConsumerFactory<>(config, new StringDeserializer(), deserializer);
    }

    @Bean
    public ConcurrentKafkaListenerContainerFactory<String, ReportResultMessage> reportResultListenerContainerFactory(
            KafkaTemplate<String, Object> kafkaTemplate,
            ReportResultRecoveryHandler recoveryHandler) {

        ConcurrentKafkaListenerContainerFactory<String, ReportResultMessage> factory =
                new ConcurrentKafkaListenerContainerFactory<>();
        factory.setConsumerFactory(reportResultConsumerFactory());
        factory.setCommonErrorHandler(errorHandler(kafkaTemplate, recoveryHandler));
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

    private CommonErrorHandler errorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            ReportResultRecoveryHandler recoveryHandler) {

        DeadLetterPublishingRecoverer dltRecoverer = new DeadLetterPublishingRecoverer(kafkaTemplate, KafkaConsumerConfig::dotDltDestination);

        DefaultErrorHandler handler = new DefaultErrorHandler((record, ex) -> {
            dltRecoverer.accept(record, ex);
            if (record.value() instanceof ReportResultMessage message) {
                recoveryHandler.recover(message);
            }
        }, new FixedBackOff(0L, 3L));

        handler.setRetryListeners((record, ex, deliveryAttempt) ->
                log.warn("Kafka 재시도 - {}번째 시도, 원인: {}", deliveryAttempt, ex.getMessage())
        );

        return handler;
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
