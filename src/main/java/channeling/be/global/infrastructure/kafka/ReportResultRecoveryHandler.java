package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultRecoveryHandler {

    private final TaskRepository taskRepository;
    private final RedisUtil redisUtil;

    @Transactional(readOnly = true)
    public void recover(ReportResultMessage message) {
        try {
            taskRepository.findByIdFetchWithReportAndMember(message.taskId())
                    .ifPresentOrElse(
                            task -> {
                                Long userId = task.getReport().getVideo().getChannel().getMember().getId();
                                redisUtil.publishFailure(userId, message.step());
                            },
                            () -> log.error("SSE 실패 알림 불가 - Task 조회 실패, taskId: {}", message.taskId())
                    );
        } catch (Exception e) {
            log.error("DLT 후처리 중 오류 - taskId: {}, step: {}", message.taskId(), message.step(), e);
        }
    }
}
