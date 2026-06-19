package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultRecoveryHandler {

    private final TaskRepository taskRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public void recover(ReportResultMessage message) {
        log.error("최대 재시도 초과, DLT 복구 시작 - taskId: {}, step: {}", message.getTaskId(), message.getStep());
        try {
            switch (message.getStep()) {
                case "overview" -> taskRepository.failOverviewStatus(message.getTaskId());
                case "analysis" -> taskRepository.failAnalysisStatus(message.getTaskId());
                default -> log.warn("알 수 없는 step - taskId: {}, step: {}", message.getTaskId(), message.getStep());
            }

            taskRepository.findByIdFetchWithReportAndMember(message.getTaskId())
                    .ifPresentOrElse(
                            task -> {
                                Long userId = task.getReport().getVideo().getChannel().getMember().getId();
                                Long reportId = task.getReport().getId();
                                eventPublisher.publishEvent(new RedisPublishEvent(userId, message.getStep(), false, reportId));
                            },
                            () -> log.error("SSE 실패 알림 불가 - Task 조회 실패, taskId: {}", message.getTaskId())
                    );
        } catch (Exception e) {
            log.error("DLT 후처리 중 오류 - taskId: {}, step: {}", message.getTaskId(), message.getStep(), e);
        }
    }
}
