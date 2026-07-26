package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.RecommendReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import com.fasterxml.jackson.databind.JsonNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendReportResultKafkaConsumer {

    private static final String STEP_RECOMMEND = "recommend";

    private final RecommendReportRepository recommendReportRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @KafkaListener(
            topics = "${spring.kafka.topic.recommend-report-result}",
            groupId = "channeling-be-recommend-report-result",
            containerFactory = "recommendReportResultListenerContainerFactory"
    )
    public void consume(RecommendReportResultMessage message) {
        log.info("📨 추천 리포트 결과 수신 - success={}, recommendReportId={}, userId={}",
                message.success(), message.recommendReportId(), message.userId());

        RecommendReport report = recommendReportRepository.findById(message.recommendReportId())
                .orElse(null);
        if (report == null) {
            log.error("추천 리포트를 찾을 수 없음 - recommendReportId: {}", message.recommendReportId());
            return;
        }

        if (message.success() && message.result() != null) {
            JsonNode result = message.result();
            report.complete(
                    toJson(result.get("summary")),
                    toJson(result.get("comment_analysis")),
                    toJson(result.get("metrics")),
                    toJson(result.get("algorithm_optimization")),
                    toJson(result.get("overview_summary"))
            );
            log.info("추천 리포트 저장 완료 - recommendReportId: {}", report.getId());
        } else {
            report.fail();
            log.warn("추천 리포트 생성 실패 응답 수신 - recommendReportId: {}", report.getId());
        }

        eventPublisher.publishEvent(
                new RedisPublishEvent(message.userId(), STEP_RECOMMEND, message.success(), report.getId()));
    }

    private String toJson(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.toString();
    }
}
