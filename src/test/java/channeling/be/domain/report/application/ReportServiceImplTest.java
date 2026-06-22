package channeling.be.domain.report.application;

import channeling.be.domain.log.domain.DeleteType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.domain.video.domain.repository.VideoRepository;
import channeling.be.global.infrastructure.kafka.KafkaMessageProducer;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportPublishCommand;
import channeling.be.global.infrastructure.redis.RedisUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @InjectMocks
    private ReportServiceImpl reportService;

    @Mock
    private TaskRepository taskRepository;
    @Mock
    private ReportRepository reportRepository;
    @Mock
    private VideoRepository videoRepository;
    @Mock
    private RedisUtil redisUtil;
    @Mock
    private ReportDeleteService reportDeleteService;
    @Mock
    private KafkaMessageProducer kafkaMessageProducer;

    private Member member;
    private Video video;

    private static final Long MEMBER_ID = 1L;
    private static final Long VIDEO_ID = 100L;
    private static final Long NEW_REPORT_ID = 77L;
    private static final Long NEW_TASK_ID = 88L;
    private static final LocalDate START_DATE = LocalDate.of(2026, 3, 1);
    private static final LocalDate END_DATE = LocalDate.of(2026, 4, 1);

    @BeforeEach
    void setUp() {
        member = mock(Member.class);
        lenient().when(member.getId()).thenReturn(MEMBER_ID);
        lenient().when(member.getPlan()).thenReturn(SubscriptionPlan.ADMIN); // 크레딧 검사 스킵

        video = mock(Video.class);
        lenient().when(video.getId()).thenReturn(VIDEO_ID);

        // 레이스 컨디션 락 획득 성공
        lenient().when(redisUtil.setIfAbsent(anyString(), anyString(), anyLong())).thenReturn(true);
        // 영상 존재 + 소유권 확인 통과
        lenient().when(videoRepository.existsById(VIDEO_ID)).thenReturn(true);
        lenient().when(videoRepository.findByIdWithMemberId(VIDEO_ID, MEMBER_ID)).thenReturn(Optional.of(video));
        // 구글 토큰 TTL 충분
        lenient().when(redisUtil.getGoogleAccessTokenExpire(MEMBER_ID)).thenReturn(200L);
        lenient().when(redisUtil.getGoogleAccessToken(MEMBER_ID)).thenReturn("token");
        // Report/Task 저장 시 ID가 부여된 엔티티 반환
        Report savedReport = mock(Report.class);
        lenient().when(savedReport.getId()).thenReturn(NEW_REPORT_ID);
        lenient().when(reportRepository.save(any(Report.class))).thenReturn(savedReport);
        Task savedTask = mock(Task.class);
        lenient().when(savedTask.getId()).thenReturn(NEW_TASK_ID);
        lenient().when(taskRepository.save(any(Task.class))).thenReturn(savedTask);
    }

    @Test
    @DisplayName("기존 리포트가 있으면 previousReportId에 기존 ID를 담고 기존 리포트를 삭제한다")
    void createReport_withExistingReport_capturesPreviousReportIdAndDeletes() {
        Long existingReportId = 55L;
        Report existingReport = mock(Report.class);
        lenient().when(existingReport.getId()).thenReturn(existingReportId);
        given(reportRepository.findByVideoAndMember(VIDEO_ID, MEMBER_ID)).willReturn(Optional.of(existingReport));
        // checkPending: 진행 중인 task 없음
        given(taskRepository.findByReportId(existingReportId)).willReturn(Optional.empty());

        reportService.createReport(member, VIDEO_ID, START_DATE, END_DATE);

        verify(reportDeleteService).deleteExistingReport(existingReport, video, member, DeleteType.REPLACED);

        ReportPublishCommand command = captureCommand();
        assertThat(command.previousReportId()).isEqualTo(existingReportId);
    }

    @Test
    @DisplayName("기존 리포트가 없으면 previousReportId는 null이고 삭제를 호출하지 않는다")
    void createReport_withoutExistingReport_previousReportIdIsNull() {
        given(reportRepository.findByVideoAndMember(VIDEO_ID, MEMBER_ID)).willReturn(Optional.empty());

        reportService.createReport(member, VIDEO_ID, START_DATE, END_DATE);

        verify(reportDeleteService, never()).deleteExistingReport(any(), any(), any(), any());

        ReportPublishCommand command = captureCommand();
        assertThat(command.previousReportId()).isNull();
    }

    @Test
    @DisplayName("요청 파라미터가 ReportPublishCommand에 올바르게 매핑되어 발행된다")
    void createReport_mapsAllFieldsToCommand() {
        given(reportRepository.findByVideoAndMember(VIDEO_ID, MEMBER_ID)).willReturn(Optional.empty());

        var result = reportService.createReport(member, VIDEO_ID, START_DATE, END_DATE);

        assertThat(result.reportId()).isEqualTo(NEW_REPORT_ID);
        assertThat(result.videoId()).isEqualTo(VIDEO_ID);

        ReportPublishCommand command = captureCommand();
        assertThat(command.taskId()).isEqualTo(NEW_TASK_ID);
        assertThat(command.reportId()).isEqualTo(NEW_REPORT_ID);
        assertThat(command.googleAccessToken()).isEqualTo("token");
        assertThat(command.userId()).isEqualTo(MEMBER_ID);
        assertThat(command.startDate()).isEqualTo(START_DATE);
        assertThat(command.endDate()).isEqualTo(END_DATE);
    }

    @Test
    @DisplayName("처리 후 finally에서 레이스 컨디션 락을 해제한다")
    void createReport_releasesLockInFinally() {
        given(reportRepository.findByVideoAndMember(VIDEO_ID, MEMBER_ID)).willReturn(Optional.empty());

        reportService.createReport(member, VIDEO_ID, START_DATE, END_DATE);

        String expectedLockKey = "REPORT_CREATE_LOCK:" + MEMBER_ID + ":" + VIDEO_ID;
        verify(redisUtil).deleteData(eq(expectedLockKey));
    }

    private ReportPublishCommand captureCommand() {
        ArgumentCaptor<ReportPublishCommand> captor = ArgumentCaptor.forClass(ReportPublishCommand.class);
        verify(kafkaMessageProducer).sendReportMessagesAfterCommit(captor.capture());
        return captor.getValue();
    }
}
