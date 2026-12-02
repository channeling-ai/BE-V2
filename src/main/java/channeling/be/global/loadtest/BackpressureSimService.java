package channeling.be.global.loadtest;

import java.util.concurrent.TimeUnit;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

/**
 * 백프레셔 재현 전용 (프로파일 loadtest). 운영 코드 아님.
 *
 * 실제 로그인 사후처리(채널동기화·트렌드·아이디어)와 리포트 알림(Kafka/SSE)이
 * 모두 같은 기본 @Async executor(core5/max8/queue50/CallerRuns)를 공유하는 상황을,
 * 외부 API를 sleep으로 대체해 그대로 재현한다. (실제 서비스/외부 호출은 건드리지 않음)
 */
@Slf4j
@Component
@Profile("loadtest")
public class BackpressureSimService {

    private final Timer victimWait;

    @Value("${loadtest.sim.trend-ms:11000}")
    private long trendMs;      // 트렌드(FastAPI→구글트렌드) ~11s
    @Value("${loadtest.sim.channel-ms:4000}")
    private long channelMs;    // 채널 동기화(YouTube) ~4s
    @Value("${loadtest.sim.idea-ms:5}")
    private long ideaMs;       // 아이디어 정리(DB) ~5ms

    public BackpressureSimService(MeterRegistry registry) {
        // 리포트 알림(피해자) 태스크가 같은 풀에서 얼마나 굶었는지 → p95를 Grafana로
        this.victimWait = Timer.builder("async.victim.wait")
                .description("리포트 알림(피해자) 태스크가 큐에서 대기한 시간")
                .publishPercentileHistogram()
                .register(registry);
    }

    // ── 로그인 사후처리 흉내: 무거운 외부 API를 sleep으로 대체 ──
    // 실제 로그인 사후처리와 같은 loginExecutor 풀을 쓴다
    @Async("loginExecutor")
    public void simulateTrend()   { sleep(trendMs); }
    @Async("loginExecutor")
    public void simulateChannel() { sleep(channelMs); }
    @Async("loginExecutor")
    public void simulateIdea()    { sleep(ideaMs); }

    // ── 리포트 완료 알림(Kafka/SSE) 흉내: 가벼운 태스크. eventExecutor로 격리 → 로그인 폭주에 안 굶는다. ──
    @Async("eventExecutor")
    public void simulateReportNotify(long submitNanos) {
        long waitedNanos = System.nanoTime() - submitNanos;   // 제출→실행까지 = 큐 대기시간
        victimWait.record(waitedNanos, TimeUnit.NANOSECONDS);
        sleep(5);
    }

    private void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
