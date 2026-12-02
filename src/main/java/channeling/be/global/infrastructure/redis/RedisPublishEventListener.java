package channeling.be.global.infrastructure.redis;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Component
@RequiredArgsConstructor
public class RedisPublishEventListener {

    private final RedisUtil redisUtil;

    @Async("eventExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(RedisPublishEvent event) {
        if (event.success()) {
            redisUtil.publishSuccess(event.userId(), event.step(), event.reportId());
        } else {
            redisUtil.publishFailure(event.userId(), event.step(), event.reportId());
        }
    }
}
