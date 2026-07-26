package channeling.be.domain.dummy.infrastructure;

import channeling.be.global.infrastructure.redis.RedisUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RedisDummyReportLockTest {

    private static final String VIDEO_ID = "dQw4w9WgXcQ";
    private static final String KEY = "DUMMY_REPORT_LOCK_" + VIDEO_ID;

    @Mock RedisUtil redisUtil;

    RedisDummyReportLock lock;

    @BeforeEach
    void setUp() {
        lock = new RedisDummyReportLock(redisUtil);
        ReflectionTestUtils.setField(lock, "readTimeoutSeconds", 300L);
        ReflectionTestUtils.setField(lock, "timeoutMarginSeconds", 30L);
    }

    @Test
    void acquire_setsKeyWithTtlEqualToGenerationBudget() {
        given(redisUtil.setIfAbsent(eq(KEY), anyString(), eq(330L))).willReturn(true);

        assertThat(lock.acquire(VIDEO_ID)).isPresent();
    }

    @Test
    void acquire_returnsEmptyWhenKeyAlreadyExists() {
        given(redisUtil.setIfAbsent(eq(KEY), anyString(), anyLong())).willReturn(false);

        assertThat(lock.acquire(VIDEO_ID)).isEmpty();
    }

    @Test
    void acquire_proceedsWithoutLockWhenRedisIsDown() {
        willThrow(new RedisConnectionFailureException("down"))
                .given(redisUtil).setIfAbsent(anyString(), anyString(), anyLong());

        // 중복 생성 방지는 best-effort — Redis 장애가 체험 요청을 실패시키지 않는다
        assertThat(lock.acquire(VIDEO_ID)).isPresent();
    }

    @Test
    void release_deletesOnlyWhenTokenMatches() {
        Optional<String> token = tokenFrom();

        lock.release(VIDEO_ID, token.orElseThrow());

        verify(redisUtil).deleteIfValueMatches(KEY, token.orElseThrow());
    }

    @Test
    void release_swallowsRedisFailure_ttlWillReclaim() {
        willThrow(new RedisConnectionFailureException("down"))
                .given(redisUtil).deleteIfValueMatches(anyString(), anyString());

        assertThatCode(() -> lock.release(VIDEO_ID, "token")).doesNotThrowAnyException();
    }

    private Optional<String> tokenFrom() {
        given(redisUtil.setIfAbsent(eq(KEY), anyString(), anyLong())).willReturn(true);
        return lock.acquire(VIDEO_ID);
    }
}
