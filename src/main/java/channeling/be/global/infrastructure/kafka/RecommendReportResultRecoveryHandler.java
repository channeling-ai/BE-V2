package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.RecommendReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

// 결과 컨슈머 최대 재시도 초과(DLT) 시 리포트를 FAILED로 마킹하고 실패 SSE를 발행한다.
@Slf4j
@Component
@RequiredArgsConstructor
public class RecommendReportResultRecoveryHandler {

    private static final String STEP_RECOMMEND = "recommend";

    private final RecommendReportRepository recommendReportRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void recover(RecommendReportResultMessage message) {
        log.error("최대 재시도 초과, DLT 복구 시작 - recommendReportId: {}", message.recommendReportId());
        try {
            recommendReportRepository.findById(message.recommendReportId())
                    .ifPresent(report -> report.fail());
            eventPublisher.publishEvent(
                    new RedisPublishEvent(message.userId(), STEP_RECOMMEND, false, message.recommendReportId()));
        } catch (Exception e) {
            log.error("DLT 후처리 중 오류 - recommendReportId: {}", message.recommendReportId(), e);
        }
    }
}
