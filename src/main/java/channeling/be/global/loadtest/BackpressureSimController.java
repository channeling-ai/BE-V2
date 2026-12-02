package channeling.be.global.loadtest;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 백프레셔 재현 트리거 (프로파일 loadtest). 운영 코드 아님.
 * 로그인 1건 = 무거운 async 3개 + 리포트 알림(피해자) 1개를 같은 풀에 던지고 즉시 응답(fire-and-forget).
 */
@RestController
@RequestMapping("/dev/backpressure")
@Profile("loadtest")
@RequiredArgsConstructor
public class BackpressureSimController {

    private final BackpressureSimService sim;

    @PostMapping("/login-sim")
    public String loginSim() {
        sim.simulateTrend();
        sim.simulateChannel();
        sim.simulateIdea();
        sim.simulateReportNotify(System.nanoTime());   // 같은 풀로 던져지는 '피해자'
        return "submitted";
    }
}
