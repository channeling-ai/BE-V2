package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.global.infrastructure.kafka.dto.producer.RecommendReportKafkaEvent;
import channeling.be.global.infrastructure.kafka.dto.producer.RecommendReportKafkaMessage;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecommendReportKafkaEventListener {

    private static final String STEP_RECOMMEND = "recommend";

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final NewTopic recommendReportTopic;
    private final RecommendReportRepository recommendReportRepository;
    private final RedisUtil redisUtil;
    private final TransactionTemplate transactionTemplate;

    @Async("eventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleRecommendReportKafkaEvent(RecommendReportKafkaEvent event) {
        try {
            kafkaTemplate.executeInTransaction(ops -> {
                ops.send(recommendReportTopic.name(), new RecommendReportKafkaMessage(
                        event.recommendReportId(), event.youtubeVideoId(), event.userId()));
                return null;
            });
            log.info("추천 리포트 Kafka 발행 완료 - recommendReportId: {}", event.recommendReportId());
        } catch (Exception ex) {
            log.error("추천 리포트 Kafka 발행 실패 - recommendReportId: {}", event.recommendReportId(), ex);
            handleFailure(event.recommendReportId(), event.userId());
        }
    }

    private void handleFailure(Long recommendReportId, Long userId) {
        try {
            transactionTemplate.executeWithoutResult(status ->
                    recommendReportRepository.findById(recommendReportId)
                            .ifPresent(report -> report.fail()));
            redisUtil.publishFailure(userId, STEP_RECOMMEND, recommendReportId);
        } catch (Exception e) {
            log.error("추천 리포트 발행 실패 후처리 중 오류 - recommendReportId: {}", recommendReportId, e);
        }
    }
}
