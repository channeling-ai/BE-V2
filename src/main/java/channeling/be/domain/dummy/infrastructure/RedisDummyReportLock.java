package channeling.be.domain.dummy.infrastructure;

import channeling.be.domain.dummy.application.DummyReportLock;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

/**
 * SETNX 기반 분산 락. BE가 2대 이상 뜨므로 로컬 맵으로는 인스턴스 간 중복을 막을 수 없다.
 * TTL(= 생성 대기 상한)로 고착을 방지하므로 별도 정리 작업이 없다.
 * Redis 장애는 체험 요청을 실패시키지 않는다 — 중복 생성 방지는 best-effort다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RedisDummyReportLock implements DummyReportLock {

    private static final String KEY_PREFIX = "DUMMY_REPORT_LOCK_";

    private final RedisUtil redisUtil;

    /** 생성이 최대로 걸릴 수 있는 시간과 같게 둔다 — 요청이 죽어도 그 이후엔 락이 회수된다. */
    @Value("${dummy-report.llm.read-timeout-seconds:300}")
    private long readTimeoutSeconds;
    @Value("${dummy-report.generation-timeout-margin-seconds:30}")
    private long timeoutMarginSeconds;

    @Override
    public Optional<String> acquire(String youtubeVideoId) {
        String token = UUID.randomUUID().toString();
        try {
            boolean acquired = Boolean.TRUE.equals(
                    redisUtil.setIfAbsent(key(youtubeVideoId), token, readTimeoutSeconds + timeoutMarginSeconds));
            return acquired ? Optional.of(token) : Optional.empty();
        } catch (Exception e) {
            // 락을 확인할 수 없다고 체험을 막지는 않는다. 최악의 경우 중복 생성이 될 뿐이다.
            log.warn("더미 리포트 락 획득 실패 — 락 없이 생성을 진행한다. videoId: {}", youtubeVideoId, e);
            return Optional.of(token);
        }
    }

    @Override
    public void release(String youtubeVideoId, String token) {
        try {
            redisUtil.deleteIfValueMatches(key(youtubeVideoId), token);
        } catch (Exception e) {
            // 해제에 실패해도 TTL이 회수한다.
            log.warn("더미 리포트 락 해제 실패 - videoId: {}", youtubeVideoId, e);
        }
    }

    private String key(String youtubeVideoId) {
        return KEY_PREFIX + youtubeVideoId;
    }
}
