package channeling.be.global.infrastructure.batch;

import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.ReportResultRecoveryHandler;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class PendingTaskReaperTest {

    private final TaskRepository taskRepository = mock(TaskRepository.class);
    private final ReportResultRecoveryHandler recoveryHandler = mock(ReportResultRecoveryHandler.class);

    private PendingTaskReaper reaper(boolean dryRun, int maxBatch) {
        return new PendingTaskReaper(taskRepository, recoveryHandler, 15, dryRun, maxBatch);
    }

    @Test
    @DisplayName("dry-run이면 대상을 조회만 하고 종결하지 않는다")
    void dryRunDoesNotTerminate() {
        given(taskRepository.findStalePendingTaskIds(any(), any())).willReturn(List.of(1L, 2L));

        reaper(true, 100).reapStalePending();

        verify(recoveryHandler, never()).terminateAllPending(any());
    }

    @Test
    @DisplayName("dry-run이 아니면 대상마다 종결하고, 한 건이 실패해도 나머지는 계속한다")
    void terminatesEachAndContinuesOnFailure() {
        given(taskRepository.findStalePendingTaskIds(any(), any())).willReturn(List.of(1L, 2L, 3L));
        willThrow(new RuntimeException("boom")).given(recoveryHandler).terminateAllPending(2L);

        reaper(false, 100).reapStalePending();

        verify(recoveryHandler).terminateAllPending(1L);
        verify(recoveryHandler).terminateAllPending(2L);
        verify(recoveryHandler).terminateAllPending(3L);
    }

    @Test
    @DisplayName("조회 상한(max-batch)과 임계 시각(지금 - 15분)으로 조회한다")
    void queriesWithBatchLimitAndThreshold() {
        given(taskRepository.findStalePendingTaskIds(any(), any())).willReturn(List.of());
        LocalDateTime before = LocalDateTime.now().minusMinutes(15);

        reaper(false, 30).reapStalePending();

        LocalDateTime after = LocalDateTime.now().minusMinutes(15);
        verify(taskRepository).findStalePendingTaskIds(
                org.mockito.ArgumentMatchers.argThat(t -> !t.isBefore(before) && !t.isAfter(after)),
                eq((Pageable) PageRequest.of(0, 30)));
    }

    @Test
    @DisplayName("킬 스위치: reaper.pending.enabled=true일 때만 빈이 만들어진다")
    void beanOnlyWhenEnabled() {
        ApplicationContextRunner runner = new ApplicationContextRunner()
                .withBean(TaskRepository.class, () -> taskRepository)
                .withBean(ReportResultRecoveryHandler.class, () -> recoveryHandler)
                .withUserConfiguration(PendingTaskReaper.class);

        runner.run(context -> assertThat(context).doesNotHaveBean(PendingTaskReaper.class));
        runner.withPropertyValues("reaper.pending.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(PendingTaskReaper.class));
        runner.withPropertyValues("reaper.pending.enabled=true")
                .run(context -> assertThat(context).hasSingleBean(PendingTaskReaper.class));
    }
}
