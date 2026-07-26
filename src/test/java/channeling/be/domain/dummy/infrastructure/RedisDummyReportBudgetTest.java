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
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisDummyReportBudgetTest {

    @Mock RedisUtil redisUtil;

    RedisDummyReportBudget budget;

    @BeforeEach
    void setUp() {
        budget = new RedisDummyReportBudget(redisUtil);
        ReflectionTestUtils.setField(budget, "dailyBudgetUsd", 2.0);
    }

    @Test
    void noSpendYet_isNotExhausted() {
        given(redisUtil.getData(contains("DUMMY_BUDGET_"))).willReturn(null);

        assertThat(budget.isExhausted()).isFalse();
    }

    @Test
    void belowLimit_isNotExhausted() {
        given(redisUtil.getData(anyString())).willReturn("1999999"); // 1.999999 USD

        assertThat(budget.isExhausted()).isFalse();
    }

    @Test
    void atLimit_isExhausted() {
        given(redisUtil.getData(anyString())).willReturn("2000000"); // 정확히 2.0 USD

        assertThat(budget.isExhausted()).isTrue();
    }

    @Test
    void redisFailure_failsClosed() {
        willThrow(new RedisConnectionFailureException("down")).given(redisUtil).getData(anyString());

        // 여기서 열어주면 막으려던 비용이 그대로 샌다
        assertThat(budget.isExhausted()).isTrue();
    }

    @Test
    void add_accumulatesInMicroUsd() {
        given(redisUtil.incrementWithTtl(anyString(), anyLong(), anyLong())).willReturn(42_000L);

        budget.add(0.042);

        // 부동소수 누적 대신 정수 INCRBY — 오차와 경합을 함께 피한다
        verify(redisUtil).incrementWithTtl(contains("DUMMY_BUDGET_"), eq(42_000L), eq(172_800L));
    }

    @Test
    void add_ignoresZeroOrNegative() {
        budget.add(0.0);

        verify(redisUtil, never()).incrementWithTtl(anyString(), anyLong(), anyLong());
    }

    @Test
    void add_swallowsRedisFailure() {
        willThrow(new RedisConnectionFailureException("down"))
                .given(redisUtil).incrementWithTtl(anyString(), anyLong(), anyLong());

        // 생성이 이미 끝난 뒤다 — 누적 실패로 사용자 응답을 깨뜨리지 않는다
        assertThatCode(() -> budget.add(0.01)).doesNotThrowAnyException();
    }
}
