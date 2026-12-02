package channeling.be.global.config;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

class AsyncConfigTest {

    private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
    private final AsyncConfig config = new AsyncConfig(registry);

    private String threadNameOf(Executor executor) throws Exception {
        return CompletableFuture.supplyAsync(() -> Thread.currentThread().getName(), executor)
                .get(5, TimeUnit.SECONDS);
    }

    private void fill(ThreadPoolTaskExecutor executor, int count, CountDownLatch release) {
        for (int i = 0; i < count; i++) {
            executor.execute(() -> {
                try {
                    release.await();
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
    }

    @Test
    @DisplayName("풀마다 스레드 이름 접두사가 달라 로그로 분리 여부를 확인할 수 있다")
    void threadNamePrefixes() throws Exception {
        assertThat(threadNameOf(config.loginExecutor())).startsWith("login-");
        assertThat(threadNameOf(config.eventExecutor())).startsWith("event-");
        assertThat(threadNameOf(config.getAsyncExecutor())).startsWith("async-");
    }

    @Test
    @DisplayName("login 풀이 가득 차도 event 풀은 바로 실행된다")
    void loginSaturationDoesNotBlockEvent() throws Exception {
        ThreadPoolTaskExecutor login = (ThreadPoolTaskExecutor) config.loginExecutor();
        CountDownLatch release = new CountDownLatch(1);
        try {
            fill(login, 8 + 50, release); // max 8 + queue 50을 정확히 채운다
            assertThat(threadNameOf(config.eventExecutor())).startsWith("event-");
        } finally {
            release.countDown();
        }
    }

    @Test
    @DisplayName("풀과 큐가 모두 차면 호출 스레드에서 실행하고 caller-run 횟수를 센다")
    void callerRunsCounted() {
        ThreadPoolTaskExecutor login = (ThreadPoolTaskExecutor) config.loginExecutor();
        CountDownLatch release = new CountDownLatch(1);
        String caller = Thread.currentThread().getName();
        String[] ranOn = new String[1];
        try {
            fill(login, 8 + 50, release);
            login.execute(() -> ranOn[0] = Thread.currentThread().getName());

            assertThat(ranOn[0]).isEqualTo(caller);
            assertThat(registry.get("async.caller.runs").tag("executor", "login").counter().count())
                    .isEqualTo(1.0);
        } finally {
            release.countDown();
        }
    }
}
