package channeling.be.global.infrastructure.batch;

import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.ReportResultRecoveryHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 오래 PENDING인 리포트 Task 회수 스케줄러.
 * <p>
 * 커밋 뒤 Kafka 발행 전에 서버가 죽거나, LLM 워커가 응답하지 않거나, 헤더 없는 역직렬화 실패처럼
 * 어떤 경로로도 종결되지 못한 Task를 시간 기준으로 FAILED로 종결하고 실패 알림을 보낸다.
 * <p>
 * 안전장치
 * <ul>
 *   <li>킬 스위치: {@code reaper.pending.enabled=true}일 때만 빈이 만들어진다(기본 false).</li>
 *   <li>dry-run: {@code reaper.pending.dry-run=true}면 대상만 로그로 남긴다(기본 true).</li>
 *   <li>스윕 상한: 한 번에 {@code reaper.pending.max-batch}건까지만 처리한다.</li>
 * </ul>
 * 종결은 {@link ReportResultRecoveryHandler#terminateAllPending}의 가드 업데이트(PENDING일 때만)로 하므로,
 * 여러 인스턴스가 동시에 돌거나 방금 COMPLETED된 스텝이 있어도 이중 종결·오종결이 나지 않는다.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "reaper.pending.enabled", havingValue = "true")
public class PendingTaskReaper {

    private final TaskRepository taskRepository;
    private final ReportResultRecoveryHandler recoveryHandler;
    private final int thresholdMinutes;
    private final boolean dryRun;
    private final int maxBatch;

    public PendingTaskReaper(
            TaskRepository taskRepository,
            ReportResultRecoveryHandler recoveryHandler,
            @Value("${reaper.pending.threshold-minutes:15}") int thresholdMinutes,
            @Value("${reaper.pending.dry-run:true}") boolean dryRun,
            @Value("${reaper.pending.max-batch:100}") int maxBatch) {
        this.taskRepository = taskRepository;
        this.recoveryHandler = recoveryHandler;
        this.thresholdMinutes = thresholdMinutes;
        this.dryRun = dryRun;
        this.maxBatch = maxBatch;
    }

    @Scheduled(fixedDelayString = "${reaper.pending.interval-ms:300000}",
            initialDelayString = "${reaper.pending.interval-ms:300000}")
    public void reapStalePending() {
        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(thresholdMinutes);
        List<Long> taskIds = taskRepository.findStalePendingTaskIds(cutoff, PageRequest.of(0, maxBatch));
        if (taskIds.isEmpty()) {
            return;
        }

        if (dryRun) {
            log.warn("[리퍼][dry-run] 종결 대상 {}건 (임계 {}분, 상한 {}건) - taskIds: {}",
                    taskIds.size(), thresholdMinutes, maxBatch, taskIds);
            return;
        }

        log.warn("[리퍼] 오래 PENDING인 Task {}건 종결 시작 (임계 {}분, 상한 {}건)", taskIds.size(), thresholdMinutes, maxBatch);
        for (Long taskId : taskIds) {
            try {
                recoveryHandler.terminateAllPending(taskId);
            } catch (Exception e) {
                log.error("[리퍼] Task 종결 실패 - taskId: {}", taskId, e);
            }
        }
        log.info("[리퍼] 종결 스윕 완료 - 대상 {}건", taskIds.size());
    }
}
