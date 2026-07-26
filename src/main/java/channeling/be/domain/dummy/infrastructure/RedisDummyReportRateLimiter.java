package channeling.be.domain.dummy.infrastructure;

import channeling.be.domain.dummy.application.DummyReportRateLimiter;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 고정 창(fixed window) 카운터 2개 — 시간 창과 일 창. 하나라도 초과하면 거절한다.
 * 창 경계에서 두 배까지 통과할 수 있지만(고정 창의 알려진 한계), 체험 기능의 남용 억제에는 충분하고
 * 슬라이딩 윈도우보다 Redis 연산이 싸다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RedisDummyReportRateLimiter implements DummyReportRateLimiter {

    private static final String HOURLY_KEY_PREFIX = "DUMMY_RATE_H_";
    private static final String DAILY_KEY_PREFIX = "DUMMY_RATE_D_";
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHH");
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    private static final long HOUR_TTL_SECONDS = Duration.ofHours(1).toSeconds();
    private static final long DAY_TTL_SECONDS = Duration.ofDays(1).toSeconds();

    private final RedisUtil redisUtil;

    @Value("${dummy-report.rate-limit.ip-hourly:40}")
    private long hourlyLimit;
    @Value("${dummy-report.rate-limit.ip-daily:200}")
    private long dailyLimit;

    @Override
    public boolean tryConsume(String clientIp) {
        LocalDateTime now = LocalDateTime.now(ZONE);
        try {
            // 두 창 모두 먼저 올린 뒤 판정한다 — 시간 창에서 걸렸다고 일 창을 건너뛰면
            // 일 한도가 실제 요청 수보다 느리게 차오른다.
            long hourly = redisUtil.incrementWithTtl(
                    HOURLY_KEY_PREFIX + clientIp + "_" + now.format(HOUR_FORMAT), 1, HOUR_TTL_SECONDS);
            long daily = redisUtil.incrementWithTtl(
                    DAILY_KEY_PREFIX + clientIp + "_" + now.format(DAY_FORMAT), 1, DAY_TTL_SECONDS);

            boolean allowed = hourly <= hourlyLimit && daily <= dailyLimit;
            if (!allowed) {
                log.info("더미 리포트 IP 제한 초과 - ip: {}, 시간: {}/{}, 일: {}/{}",
                        clientIp, hourly, hourlyLimit, daily, dailyLimit);
            }
            return allowed;
        } catch (Exception e) {
            // fail-open: 카운터를 못 읽는다고 체험을 막지 않는다 (락·캐시와 동일한 판단).
            // 비용이 실제로 나가는 경로는 일일 예산이 별도로 막는다.
            log.warn("더미 리포트 IP 제한 확인 실패 — 통과시킨다. ip: {}", clientIp, e);
            return true;
        }
    }
}
