package channeling.be.domain.report.application;

import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.comment.domain.repository.CommentRepository;
import channeling.be.domain.log.domain.DeleteType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.TaskStatus;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.domain.video.domain.repository.VideoRepository;
import channeling.be.global.infrastructure.kafka.KafkaMessageProducer;
import channeling.be.global.infrastructure.kafka.dto.producer.ReportPublishCommand;
import channeling.be.global.infrastructure.redis.RedisUtil;
import channeling.be.response.exception.handler.ReportHandler;
import channeling.be.response.exception.handler.VideoHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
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
    @Mock
    private ChannelRepository channelRepository;
    @Mock
    private CommentRepository commentRepository;
    @Mock
    private channeling.be.domain.log.repository.ReportLogRepository reportLogRepository;
    @Mock
    private channeling.be.domain.member.domain.repository.MemberRepository memberRepository;

    private Member adminMember;

    private static final LocalDate START_DATE = LocalDate.of(2026, 3, 1);
    private static final LocalDate END_DATE = LocalDate.of(2026, 4, 1);

    private Task taskWithStatus(TaskStatus overview, TaskStatus analysis, TaskStatus idea) {
        return Task.builder()
                .overviewStatus(overview)
                .analysisStatus(analysis)
                .ideaStatus(idea)
                .build();
    }

    @BeforeEach
    void setUp() {
        adminMember = Member.builder()
                .id(1L)
                .plan(SubscriptionPlan.ADMIN)
                .build();
    }

    // ── createReport ──────────────────────────────────────────────

    @Test
    @DisplayName("동일 (영상, 기간) 리포트가 아직 생성 중(PENDING)이면 리포트 생성 요청을 거절한다")
    void createReport_samePeriodPending_throws() {
        Video video = Video.builder().id(1L).build();
        Report existing = Report.builder().id(5L).video(video).startDate(START_DATE).endDate(END_DATE).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findByVideo_IdAndStartDateAndEndDate(1L, START_DATE, END_DATE))
                .willReturn(Optional.of(existing));
        given(taskRepository.findByReportId(5L))
                .willReturn(Optional.of(taskWithStatus(TaskStatus.PENDING, TaskStatus.PENDING, TaskStatus.COMPLETED)));

        assertThatThrownBy(() -> reportService.createReport(adminMember, 1L, START_DATE, END_DATE))
                .isInstanceOf(ReportHandler.class);

        verify(reportDeleteService, never()).deleteExistingReport(any(), any(), any(), any());
    }

    @Test
    @DisplayName("동일 (영상, 기간) 리포트가 생성 완료 상태면 삭제 후 새로 생성한다")
    void createReport_sameCompletedPeriod_deletesAndRecreates() {
        Video video = Video.builder().id(1L).build();
        Report existing = Report.builder().id(5L).video(video).startDate(START_DATE).endDate(END_DATE).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findByVideo_IdAndStartDateAndEndDate(1L, START_DATE, END_DATE))
                .willReturn(Optional.of(existing));
        given(taskRepository.findByReportId(5L))
                .willReturn(Optional.of(taskWithStatus(TaskStatus.COMPLETED, TaskStatus.COMPLETED, TaskStatus.COMPLETED)));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.saveAndFlush(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(adminMember, 1L, START_DATE, END_DATE);

        verify(reportDeleteService).deleteExistingReport(existing, video, adminMember, DeleteType.REPLACED);
        verify(reportRepository).saveAndFlush(any());
    }

    @Test
    @DisplayName("기존 리포트가 없으면 previousReportId는 null이다")
    void createReport_withoutExistingReport_previousReportIdIsNull() {
        Video video = Video.builder().id(1L).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.saveAndFlush(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(adminMember, 1L, START_DATE, END_DATE);

        ArgumentCaptor<ReportPublishCommand> captor = ArgumentCaptor.forClass(ReportPublishCommand.class);
        verify(kafkaMessageProducer).sendReportMessagesAfterCommit(captor.capture());
        assertThat(captor.getValue().previousReportId()).isNull();
    }

    @Test
    @DisplayName("동일 기간 외 가장 최근 리포트 ID를 previousReportId로 Kafka에 전달한다")
    void createReport_passesLatestReportIdAsPrevious() {
        Video video = Video.builder().id(1L).build();
        Report previousReport = Report.builder().id(7L).video(video).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findByVideo_IdAndStartDateAndEndDate(1L, START_DATE, END_DATE))
                .willReturn(Optional.empty());
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.of(previousReport));
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.saveAndFlush(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(adminMember, 1L, START_DATE, END_DATE);

        ArgumentCaptor<ReportPublishCommand> captor = ArgumentCaptor.forClass(ReportPublishCommand.class);
        verify(kafkaMessageProducer).sendReportMessagesAfterCommit(captor.capture());
        assertThat(captor.getValue().previousReportId()).isEqualTo(7L);
    }

    @Test
    @DisplayName("요청 파라미터가 ReportPublishCommand에 올바르게 매핑되어 발행된다")
    void createReport_mapsAllFieldsToCommand() {
        Video video = Video.builder().id(1L).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        Report savedReport = Report.builder().id(10L).video(video).build();
        given(reportRepository.saveAndFlush(any())).willReturn(savedReport);
        Task savedTask = mock(Task.class);
        given(savedTask.getId()).willReturn(88L);
        given(taskRepository.save(any())).willReturn(savedTask);

        var result = reportService.createReport(adminMember, 1L, START_DATE, END_DATE);

        assertThat(result.reportId()).isEqualTo(10L);
        assertThat(result.videoId()).isEqualTo(1L);

        ArgumentCaptor<ReportPublishCommand> captor = ArgumentCaptor.forClass(ReportPublishCommand.class);
        verify(kafkaMessageProducer).sendReportMessagesAfterCommit(captor.capture());
        ReportPublishCommand command = captor.getValue();
        assertThat(command.taskId()).isEqualTo(88L);
        assertThat(command.reportId()).isEqualTo(10L);
        assertThat(command.googleAccessToken()).isEqualTo("token");
        assertThat(command.userId()).isEqualTo(adminMember.getId());
        assertThat(command.startDate()).isEqualTo(START_DATE);
        assertThat(command.endDate()).isEqualTo(END_DATE);
    }

    @Test
    @DisplayName("한도 적용 멤버는 count 조회 전에 멤버 행 비관적 락을 먼저 획득한다")
    void createReport_limitedMember_acquiresMemberLockBeforeCounting() {
        Member freeMember = Member.builder().id(2L).plan(SubscriptionPlan.FREE).build();
        Video video = Video.builder().id(1L).build();

        given(memberRepository.findByIdForUpdate(2L)).willReturn(Optional.of(freeMember));
        given(reportLogRepository.countMonthlyReports(eq(2L), any(LocalDateTime.class))).willReturn(0L);
        given(reportRepository.countMonthlyReports(eq(2L), any(LocalDateTime.class))).willReturn(0L);
        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, 2L)).willReturn(Optional.of(video));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, 2L))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(2L)).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(2L)).willReturn("token");
        given(reportRepository.saveAndFlush(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(freeMember, 1L, START_DATE, END_DATE);

        InOrder inOrder = inOrder(memberRepository, reportRepository);
        inOrder.verify(memberRepository).findByIdForUpdate(2L);
        inOrder.verify(reportRepository).countMonthlyReports(eq(2L), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("동일 (영상, 기간) 리포트가 unique 제약에 걸리면 _REPORT_ALREADY_GENERATING으로 변환한다")
    void createReport_duplicateVideoPeriod_translatesToReportHandler() {
        Video video = Video.builder().id(1L).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.saveAndFlush(any()))
                .willThrow(new DataIntegrityViolationException("duplicate key"));

        assertThatThrownBy(() -> reportService.createReport(adminMember, 1L, START_DATE, END_DATE))
                .isInstanceOf(ReportHandler.class);
    }

    @Test
    @DisplayName("리포트 생성 시 요청 기간(startDate/endDate)이 저장 엔티티에 반영된다")
    void createReport_persistsRequestedPeriod() {
        Video video = Video.builder().id(1L).build();

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                .willReturn(Optional.empty());
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.saveAndFlush(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(adminMember, 1L, START_DATE, END_DATE);

        ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
        verify(reportRepository).saveAndFlush(captor.capture());
        assertThat(captor.getValue().getStartDate()).isEqualTo(START_DATE);
        assertThat(captor.getValue().getEndDate()).isEqualTo(END_DATE);
    }

    // ── getReportListByVideo ───────────────────────────────────────

    @Test
    @DisplayName("존재하지 않는 영상 ID로 조회하면 예외가 발생한다")
    void getReportListByVideo_videoNotFound_throws() {
        given(videoRepository.existsById(99L)).willReturn(false);

        assertThatThrownBy(() -> reportService.getReportListByVideo(adminMember, 99L, 1, 8))
                .isInstanceOf(VideoHandler.class);
    }

    @Test
    @DisplayName("영상의 소유자가 아니면 예외가 발생한다")
    void getReportListByVideo_notOwner_throws() {
        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.getReportListByVideo(adminMember, 1L, 1, 8))
                .isInstanceOf(VideoHandler.class);
    }

    @Test
    @DisplayName("리포트 리스트 조회 시 페이징 정보와 리스트를 올바르게 반환한다")
    void getReportListByVideo_success() {
        Video video = Video.builder().id(1L).build();
        List<ReportRepository.ReportListItem> items = List.of(
                new ListItemFixture(1L, LocalDateTime.of(2026, 4, 1, 10, 0), START_DATE, END_DATE),
                new ListItemFixture(2L, LocalDateTime.of(2026, 3, 1, 10, 0), START_DATE, END_DATE)
        );
        Page<ReportRepository.ReportListItem> page = new PageImpl<>(items, PageRequest.of(0, 8), 2);

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findReportListByVideoAndMember(eq(1L), eq(adminMember.getId()), any(Pageable.class)))
                .willReturn(page);

        ReportResDto.ReportListRes result = reportService.getReportListByVideo(adminMember, 1L, 1, 8);

        assertThat(result.totalReportCount()).isEqualTo(2);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.size()).isEqualTo(8);
        assertThat(result.hasNext()).isFalse();
        assertThat(result.reportList()).hasSize(2);
        assertThat(result.reportList().get(0).reportId()).isEqualTo(1L);
    }

    private record ListItemFixture(Long reportId, LocalDateTime createdAt, LocalDate startDate, LocalDate endDate)
            implements ReportRepository.ReportListItem {
        @Override public Long getReportId() { return reportId; }
        @Override public LocalDateTime getCreatedAt() { return createdAt; }
        @Override public LocalDate getStartDate() { return startDate; }
        @Override public LocalDate getEndDate() { return endDate; }
    }
}
