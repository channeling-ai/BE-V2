package channeling.be.domain.dashboard.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.global.infrastructure.kafka.dto.producer.DashboardKafkaEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;

/**
 * 대시보드 생성 요청의 단일 진입점 (발행 전용).
 *
 * 수집·점수 계산·suggestion 생성은 전부 FastAPI로 위임됐다. 이 서비스는
 * 트리거(로그인 게이트 / 온보딩 완료)에서 호출되어 내부 이벤트만 발행하고,
 * 실제 Kafka 발행은 {@code DashboardKafkaEventListener}가 트랜잭션 커밋 후 처리한다.
 *
 * 호출은 반드시 커밋되는 {@code @Transactional} 컨텍스트 안에서 이뤄져야 한다
 * (AFTER_COMMIT 리스너가 동작하려면).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DashBoardBatchService {

    private static final ZoneId KST = ZoneId.of("Asia/Seoul");

    private final ApplicationEventPublisher eventPublisher;

    /**
     * 채널 하나에 대해 오늘(KST) 대시보드 생성을 요청한다.
     *
     * @param channel           대상 채널
     * @param googleAccessToken FastAPI가 YouTube 원본 수집에 쓸 액세스 토큰 (필수)
     */
    public void requestDashboard(Channel channel, String googleAccessToken) {
        LocalDate dashboardDate = LocalDate.now(KST);
        eventPublisher.publishEvent(new DashboardKafkaEvent(channel.getId(), dashboardDate, googleAccessToken));
        log.info("[DashBoardBatchService] 대시보드 발행 요청 등록 - channelId: {}, date: {}",
                channel.getId(), dashboardDate);
    }
}
