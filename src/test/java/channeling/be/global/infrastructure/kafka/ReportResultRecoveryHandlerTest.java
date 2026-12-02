package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportResultRecoveryHandlerTest {

    @InjectMocks
    private ReportResultRecoveryHandler handler;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @BeforeEach
    void setUp() {
        Member member = mock(Member.class);
        lenient().when(member.getId()).thenReturn(1L);
        Channel channel = mock(Channel.class);
        lenient().when(channel.getMember()).thenReturn(member);
        Video video = mock(Video.class);
        lenient().when(video.getChannel()).thenReturn(channel);
        Report report = mock(Report.class);
        lenient().when(report.getId()).thenReturn(100L);
        lenient().when(report.getVideo()).thenReturn(video);
        Task task = mock(Task.class);
        lenient().when(task.getReport()).thenReturn(report);

        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));
    }

    private ReportResultMessage failed(String step) {
        return new ReportResultMessage(false, 10L, 100L, step, null);
    }

    @Test
    @DisplayName("PENDING이던 overview를 FAILED로 바꾸면 실패 알림을 발행한다")
    void recover_pendingOverview_publishesFailure() {
        given(taskRepository.failOverviewStatusIfPending(10L)).willReturn(1);

        handler.recover(failed("overview"));

        verify(eventPublisher).publishEvent(new RedisPublishEvent(1L, "overview", false, 100L));
    }

    @Test
    @DisplayName("이미 COMPLETED된 analysis면 0행이 바뀌고 실패 알림을 내지 않는다")
    void recover_alreadyCompletedAnalysis_noFailure() {
        given(taskRepository.failAnalysisStatusIfPending(10L)).willReturn(0);

        handler.recover(failed("analysis"));

        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("알 수 없는 step이면 상태를 바꾸지 않고 알림도 내지 않는다")
    void recover_unknownStep_noop() {
        handler.recover(failed("unknown"));

        verify(taskRepository, never()).failOverviewStatusIfPending(any());
        verify(taskRepository, never()).failAnalysisStatusIfPending(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("리퍼 경로는 PENDING인 스텝만 종결하고 그 스텝만 알린다")
    void terminateAllPending_onlyPendingSteps() {
        given(taskRepository.failOverviewStatusIfPending(10L)).willReturn(0); // 이미 COMPLETED
        given(taskRepository.failAnalysisStatusIfPending(10L)).willReturn(1); // PENDING이었음

        handler.terminateAllPending(10L);

        verify(eventPublisher, never()).publishEvent(new RedisPublishEvent(1L, "overview", false, 100L));
        verify(eventPublisher).publishEvent(new RedisPublishEvent(1L, "analysis", false, 100L));
    }

    @Test
    @DisplayName("구버전 무조건 업데이트(failXxxStatus)는 더 이상 호출하지 않는다")
    void recover_doesNotUseUnguardedUpdate() {
        given(taskRepository.failOverviewStatusIfPending(10L)).willReturn(1);

        handler.recover(failed("overview"));

        verify(taskRepository, never()).failOverviewStatus(any());
        verify(taskRepository, never()).failAnalysisStatus(any());
    }
}
