package channeling.be.global.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

@Configuration
public class KafkaTopicConfig {

    @Value("${spring.kafka.topic.overview}")
    private String overviewTopic;

    @Value("${spring.kafka.topic.analysis}")
    private String analysisTopic;

    @Value("${spring.kafka.topic.report-result}")
    private String reportResultTopic;

    @Value("${spring.kafka.topic.dashboard}")
    private String dashboardTopic;

    @Value("${spring.kafka.topic.dashboard-result}")
    private String dashboardResultTopic;

    @Value("${spring.kafka.topic.recommend-report}")
    private String recommendReportTopic;

    @Value("${spring.kafka.topic.recommend-report-result}")
    private String recommendReportResultTopic;

    @Value("${spring.kafka.topic.partitions}")
    private int partitions;

    @Value("${spring.kafka.topic.replicas}")
    private int replicas;

    @Bean
    public NewTopic overviewTopic() {
        return TopicBuilder.name(overviewTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic analysisTopic() {
        return TopicBuilder.name(analysisTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic reportResultTopic() {
        return TopicBuilder.name(reportResultTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic reportResultDltTopic() {
        return TopicBuilder.name(reportResultTopic + ".DLT")
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic dashboardTopic() {
        return TopicBuilder.name(dashboardTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic dashboardResultTopic() {
        return TopicBuilder.name(dashboardResultTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic dashboardResultDltTopic() {
        return TopicBuilder.name(dashboardResultTopic + ".DLT")
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic recommendReportTopic() {
        return TopicBuilder.name(recommendReportTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }

    @Bean
    public NewTopic recommendReportResultTopic() {
        return TopicBuilder.name(recommendReportResultTopic)
                .partitions(partitions)
                .replicas(replicas)
                .build();
    }
}
