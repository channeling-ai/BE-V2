package channeling.be.global.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * 체험용 더미 리포트 전용 인프라.
 * 로그인 없이 누구나 호출할 수 있는 경로라, 요청이 몰려도 본 서버 처리에 영향을 주지 않도록 격리한다.
 */
@Configuration
public class DummyReportConfig {

    /**
     * 더미 리포트 생성 전용 스레드풀.
     * 큐를 짧게 두고 AbortPolicy로 즉시 거절한다 — 오래 기다리게 하느니 429로 빨리 돌려보내는 편이
     * 체험 기능에 맞고, 본 서버 요청용 커넥션/스레드도 지킬 수 있다.
     */
    @Bean
    public ThreadPoolTaskExecutor dummyReportExecutor(
            @Value("${dummy-report.executor.core-size:2}") int coreSize,
            @Value("${dummy-report.executor.queue-capacity:2}") int queueCapacity) {

        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(coreSize);
        // core와 동일 — 체험 요청 때문에 스레드가 늘어나지 않게 상한을 고정한다
        executor.setMaxPoolSize(coreSize);
        executor.setQueueCapacity(queueCapacity);
        executor.setThreadNamePrefix("dummy-report-");
        // 초과분은 즉시 거절 → RejectedExecutionException → 429
        executor.setRejectedExecutionHandler(new ThreadPoolExecutor.AbortPolicy());
        executor.initialize();
        return executor;
    }

    /**
     * FastAPI 동기 호출 전용 RestTemplate.
     * LLM 생성은 수 분이 걸릴 수 있어 공용 RestTemplate(짧은 타임아웃)을 그대로 쓸 수 없다.
     */
    @Bean
    public RestTemplate dummyReportRestTemplate(
            @Value("${dummy-report.llm.connect-timeout-seconds:5}") long connectTimeoutSeconds,
            @Value("${dummy-report.llm.read-timeout-seconds:300}") long readTimeoutSeconds) {

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(connectTimeoutSeconds));
        factory.setReadTimeout(Duration.ofSeconds(readTimeoutSeconds));
        return new RestTemplate(factory);
    }
}
