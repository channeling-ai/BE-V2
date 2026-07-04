package channeling.be.global.infrastructure.kafka;

import channeling.be.global.infrastructure.kafka.dto.consumer.DashboardResultMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * dashboard-result-v3 최대 재시도 초과 시 DLT 복구.
 *
 * 대시보드는 task/SSE 상태가 없고, 실패해도 다음날 로그인 게이트로 자연 재생성되므로
 * 별도 보상 없이 로그만 남긴다 (점수는 step별 독립이라 한 step 실패가 다른 step에 영향 없음).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DashboardResultRecoveryHandler {

    public void recover(DashboardResultMessage message) {
        log.error("[Dashboard] 최대 재시도 초과, DLT 적재 - step: {}, channelId: {}, date: {} (다음 로그인 시 재생성)",
                message.step(), message.channelId(), message.dashboardDate());
    }
}
