package channeling.be.domain.dummy.infrastructure;

import channeling.be.domain.dummy.application.DummyReportBudget;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

/**
 * 일 단위 누적 비용 카운터.
 * 금액은 **마이크로USD 정수**로 INCRBY 한다 — 부동소수 누적 오차와
 * read-modify-write 경합(여러 인스턴스 동시 갱신)을 함께 피한다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RedisDummyReportBudget implements DummyReportBudget {

    private static final String KEY_PREFIX = "DUMMY_BUDGET_";
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd");
    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");
    /** 자정 직후에도 전날 값을 조회할 수 있도록 하루보다 넉넉히 남긴다(사후 확인용). */
    private static final long TTL_SECONDS = Duration.ofHours(48).toSeconds();
    private static final long MICROS_PER_USD = 1_000_000L;

    private final RedisUtil redisUtil;

    @Value("${dummy-report.budget.daily-usd:2.0}")
    private double dailyBudgetUsd;

    @Override
    public boolean isExhausted() {
        long limitMicros = (long) (dailyBudgetUsd * MICROS_PER_USD);
        try {
            String spent = redisUtil.getData(key());
            long spentMicros = spent == null ? 0L : Long.parseLong(spent);
            boolean exhausted = spentMicros >= limitMicros;
            if (exhausted) {
                log.info("더미 리포트 일일 예산 소진 - 누적: {} USD, 상한: {} USD",
                        spentMicros / (double) MICROS_PER_USD, dailyBudgetUsd);
            }
            return exhausted;
        } catch (Exception e) {
            // fail-closed: 여기서 열어주면 막으려던 비용이 그대로 샌다.
            log.error("더미 리포트 일일 예산 확인 실패 — 생성을 막는다", e);
            return true;
        }
    }

    @Override
    public void add(double usd) {
        if (usd <= 0) {
            return;
        }
        try {
            long total = redisUtil.incrementWithTtl(key(), (long) (usd * MICROS_PER_USD), TTL_SECONDS);
            log.info("더미 리포트 비용 누적 - 이번 건: {} USD, 오늘 누적: {} USD",
                    usd, total / (double) MICROS_PER_USD);
        } catch (Exception e) {
            // 이미 생성이 끝난 뒤다. 누적 실패로 사용자 응답을 깨뜨리지 않는다(예산이 그만큼 늦게 찬다).
            log.error("더미 리포트 비용 누적 실패 - usd: {}", usd, e);
        }
    }

    private String key() {
        return KEY_PREFIX + LocalDate.now(ZONE).format(DAY_FORMAT);
    }
}
