package channeling.be.global.config;

import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class KafkaConsumerConfigDltTest {

    @Test
    @DisplayName("DLT 목적지는 선언된 토픽 이름 {topic}.DLT와 원 파티션이다")
    void dotDltDestination() {
        ConsumerRecord<String, String> record = new ConsumerRecord<>("report-result-v3", 2, 15L, "key", "value");

        TopicPartition destination = KafkaConsumerConfig.dotDltDestination(record, new RuntimeException("boom"));

        assertThat(destination.topic()).isEqualTo("report-result-v3.DLT");
        assertThat(destination.partition()).isEqualTo(2);
    }
}
