package channeling.be.global.config;

import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.jvm.ExecutorServiceMetrics;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.support.ContextPropagatingTaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    private final MeterRegistry meterRegistry;

    public AsyncConfig(MeterRegistry meterRegistry) {
        this.meterRegistry = meterRegistry;
    }

    // 기본 풀 — qualifier 없는 @Async 용. 새 @Async는 아래 전용 풀 중 하나를 지정한다.
    @Override
    public Executor getAsyncExecutor() {
        return build("async-default", "async-", 5, 8, 50);
    }

    // 로그인 사후처리 전용 풀 (@Async("loginExecutor")) — 외부 API 대기가 길다.
    // 포화돼도 event 풀엔 영향 없음. 정책은 CallerRuns 유지(유실 방지).
    @Bean("loginExecutor")
    public Executor loginExecutor() {
        return build("login", "login-", 5, 8, 50);
    }

    // 가볍고 유실되면 안 되는 이벤트(Kafka 발행·SSE 알림) 전용 풀 (@Async("eventExecutor"))
    // 로그인 폭주와 격리해 알림 지연을 막는다. 넉넉한 큐로 버스트 흡수.
    @Bean("eventExecutor")
    public Executor eventExecutor() {
        return build("event", "event-", 4, 8, 200);
    }

    // caller-run 계측 + Micrometer 바인딩이 붙은 executor 생성 헬퍼
    private Executor build(String metricName, String threadPrefix, int core, int max, int queue) {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(core);
        executor.setMaxPoolSize(max);
        executor.setQueueCapacity(queue);
        executor.setThreadNamePrefix(threadPrefix);

        Counter callerRuns = Counter.builder("async.caller.runs")
                .description("큐+풀 포화로 호출 스레드에서 직접 실행된(caller-run) 횟수")
                .tag("executor", metricName)
                .register(meterRegistry);
        executor.setRejectedExecutionHandler((runnable, poolExecutor) -> {
            callerRuns.increment();
            new ThreadPoolExecutor.CallerRunsPolicy().rejectedExecution(runnable, poolExecutor);
        });

        // 종료(배포/재시작) 시 큐에 남은 작업을 마저 실행하고 종료
        //  → 커밋 후 발행 대기 중이던 Kafka 발행이 드롭되어 리포트가 스턱 PENDING 되는 것 방지
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(20);

        // @Async 경계로 trace context(그리고 MDC)를 넘긴다 → AFTER_COMMIT Kafka 발행이 HTTP 요청과 같은 trace로 이어진다
        executor.setTaskDecorator(new ContextPropagatingTaskDecorator());

        executor.initialize();
        ExecutorServiceMetrics.monitor(meterRegistry, executor.getThreadPoolExecutor(), metricName);
        return executor;
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, method, params) ->
                log.error("비동기 작업 예외 - method: {}", method.getName(), ex);
    }
}
