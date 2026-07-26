package channeling.be.domain.dummy.infrastructure;

import channeling.be.global.infrastructure.redis.RedisUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisDummyReportRateLimiterTest {

    private static final String IP = "203.0.113.7";

    @Mock RedisUtil redisUtil;

    RedisDummyReportRateLimiter limiter;

    @BeforeEach
    void setUp() {
        limiter = new RedisDummyReportRateLimiter(redisUtil);
        ReflectionTestUtils.setField(limiter, "hourlyLimit", 10L);
        ReflectionTestUtils.setField(limiter, "dailyLimit", 50L);
    }

    @Test
    void withinBothWindows_isAllowed() {
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_H_" + IP), eq(1L), eq(3600L))).willReturn(10L);
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_D_" + IP), eq(1L), eq(86400L))).willReturn(20L);

        assertThat(limiter.tryConsume(IP)).isTrue();
    }

    @Test
    void hourlyLimitExceeded_isRejected() {
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_H_"), anyLong(), anyLong())).willReturn(11L);
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_D_"), anyLong(), anyLong())).willReturn(11L);

        assertThat(limiter.tryConsume(IP)).isFalse();
    }

    @Test
    void dailyLimitExceeded_isRejected_evenWhenHourlyIsFine() {
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_H_"), anyLong(), anyLong())).willReturn(1L);
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_D_"), anyLong(), anyLong())).willReturn(51L);

        assertThat(limiter.tryConsume(IP)).isFalse();
    }

    @Test
    void bothWindowsAreCounted_evenWhenHourlyAlreadyExceeded() {
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_H_"), anyLong(), anyLong())).willReturn(999L);
        given(redisUtil.incrementWithTtl(contains("DUMMY_RATE_D_"), anyLong(), anyLong())).willReturn(5L);

        limiter.tryConsume(IP);

        // 일 창을 건너뛰면 일 한도가 실제 요청 수보다 느리게 차오른다
        verify(redisUtil).incrementWithTtl(contains("DUMMY_RATE_D_"), eq(1L), eq(86400L));
    }

    @Test
    void redisFailure_failsOpen() {
        willThrow(new RedisConnectionFailureException("down"))
                .given(redisUtil).incrementWithTtl(anyString(), anyLong(), anyLong());

        // 카운터를 못 읽는다고 체험을 막지 않는다 — 실제 지출은 예산 상한이 따로 막는다
        assertThat(limiter.tryConsume(IP)).isTrue();
    }
}
