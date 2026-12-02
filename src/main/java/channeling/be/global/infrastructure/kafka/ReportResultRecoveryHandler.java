package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * DLT 격리 이후 사용자 Task를 종결하는 지점.
 * <p>
 * PENDING일 때만 FAILED로 바꾸는 가드 업데이트를 쓰고, 실제로 바뀐 행이 있을 때만 실패 알림을 낸다.
 * 알림은 {@link RedisPublishEvent}로 발행해 AFTER_COMMIT 리스너가 커밋 뒤에 내보낸다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultRecoveryHandler {

    private final TaskRepository taskRepository;
    private final ApplicationEventPublisher eventPublisher;

    /** 처리 실패(재시도 소진) 경로 — 값이 온전해 step을 알 수 있다. */
    @Transactional
    public void recover(ReportResultMessage message) {
        log.error("최대 재시도 초과, DLT 복구 시작 - taskId: {}, step: {}", message.taskId(), message.step());
        terminate(message.taskId(), message.step());
    }

    /** 특정 step 하나를 가드 종결한다. */
    @Transactional
    public void terminate(Long taskId, String step) {
        try {
            // userId·reportId는 가드 업데이트(clearAutomatically)로 영속성 컨텍스트가 비워지기 전에 꺼낸다.
            taskRepository.findByIdFetchWithReportAndMember(taskId).ifPresentOrElse(
                    task -> {
                        Long userId = task.getReport().getVideo().getChannel().getMember().getId();
                        Long reportId = task.getReport().getId();
                        failStep(taskId, step, userId, reportId);
                    },
                    () -> log.error("SSE 실패 알림 불가 - Task 조회 실패, taskId: {}", taskId)
            );
        } catch (Exception e) {
            log.error("DLT 후처리 중 오류 - taskId: {}, step: {}", taskId, step, e);
        }
    }

    /** 리퍼 경로 — step을 모르니 PENDING인 스텝(overview·analysis)을 모두 가드 종결한다. */
    @Transactional
    public void terminateAllPending(Long taskId) {
        try {
            taskRepository.findByIdFetchWithReportAndMember(taskId).ifPresentOrElse(
                    task -> {
                        Long userId = task.getReport().getVideo().getChannel().getMember().getId();
                        Long reportId = task.getReport().getId();
                        failStep(taskId, "overview", userId, reportId);
                        failStep(taskId, "analysis", userId, reportId);
                    },
                    () -> log.error("리퍼 종결 불가 - Task 조회 실패, taskId: {}", taskId)
            );
        } catch (Exception e) {
            log.error("리퍼 종결 중 오류 - taskId: {}", taskId, e);
        }
    }

    private void failStep(Long taskId, String step, Long userId, Long reportId) {
        int changed = switch (step) {
            case "overview" -> taskRepository.failOverviewStatusIfPending(taskId);
            case "analysis" -> taskRepository.failAnalysisStatusIfPending(taskId);
            default -> {
                log.warn("알 수 없는 step - taskId: {}, step: {}", taskId, step);
                yield 0;
            }
        };
        if (changed == 1) {
            eventPublisher.publishEvent(new RedisPublishEvent(userId, step, false, reportId));
        } else {
            log.info("이미 종결된 스텝이라 실패 처리 생략 - taskId: {}, step: {}", taskId, step);
        }
    }
}
