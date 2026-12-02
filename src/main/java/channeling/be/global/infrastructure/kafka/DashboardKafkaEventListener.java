package channeling.be.global.infrastructure.kafka;

import channeling.be.global.infrastructure.kafka.dto.producer.DashboardKafkaEvent;
import channeling.be.global.infrastructure.kafka.dto.producer.DashboardKafkaMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 트리거(로그인 게이트 / 온보딩 완료) 트랜잭션 커밋 후 dashboard-topic-v2를 발행한다.
 * 발행만 담당 — 행 생성·점수 계산은 하지 않는다(깡통 없음). 결과는 FastAPI가 dashboard-result-v3로 회신.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DashboardKafkaEventListener {

    private final KafkaTemplate<String, Object> kafkaTemplate;
    private final NewTopic dashboardTopic;

    @Async("eventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handleDashboardKafkaEvent(DashboardKafkaEvent event) {
        try {
            // 트랜잭션 프로듀서 사용 → 단일 send도 executeInTransaction 필요
            kafkaTemplate.executeInTransaction(ops -> {
                ops.send(dashboardTopic.name(), buildMessage(event));
                return null;
            });
            log.info("[Dashboard] 📤 Kafka 발행 완료 - topic: {}, channelId: {}, date: {}",
                    dashboardTopic.name(), event.channelId(), event.dashboardDate());
        } catch (Exception ex) {
            // 발행 실패해도 점수/suggestion은 다음날 로그인 게이트로 자연 재생성 → 별도 보상 없음
            log.error("[Dashboard] Kafka 발행 실패 - channelId: {}, date: {}",
                    event.channelId(), event.dashboardDate(), ex);
        }
    }

    private DashboardKafkaMessage buildMessage(DashboardKafkaEvent event) {
        return new DashboardKafkaMessage(
                event.channelId(),
                event.dashboardDate().toString(),
                event.googleAccessToken()
        );
    }
}
