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
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
    @Mock
    private ChannelRepository channelRepository;
    @Mock
    private CommentRepository commentRepository;

    private Member adminMember;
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
        adminMember = Member.builder()
                .id(1L)
                .plan(SubscriptionPlan.ADMIN)
                .build();

        private Task taskWithStatus(TaskStatus overview, TaskStatus analysis, TaskStatus idea) {
            return Task.builder()
                    .overviewStatus(overview)
                    .analysisStatus(analysis)
                    .ideaStatus(idea)
                    .build();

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


        // ── createReport ──────────────────────────────────────────────

        @Test
        @DisplayName("직전 리포트가 아직 생성 중(PENDING)이면 리포트 생성 요청을 거절한다")
        void createReport_previousReportPending_throws() {
            Video video = Video.builder().id(1L).build();
            Report previousReport = Report.builder().id(5L).video(video).build();

            given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
            given(videoRepository.existsById(1L)).willReturn(true);
            given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
            given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                    .willReturn(Optional.of(previousReport));
            given(taskRepository.findByReportId(5L))
                    .willReturn(Optional.of(taskWithStatus(TaskStatus.PENDING, TaskStatus.PENDING, TaskStatus.COMPLETED)));

            assertThatThrownBy(() -> reportService.createReport(adminMember, 1L, startDate, endDate))
                    .isInstanceOf(ReportHandler.class);
        }

        @Test
        @DisplayName("정상 리포트 생성 시 기존 리포트 삭제가 호출되지 않는다")
        void createReport_doesNotDeleteExistingReport() {
            Video video = Video.builder().id(1L).build();

            given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
            given(videoRepository.existsById(1L)).willReturn(true);
            given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
            given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                    .willReturn(Optional.empty());
            given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
            given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
            given(reportRepository.save(any())).willReturn(Report.builder().id(10L).video(video).build());
            given(taskRepository.save(any())).willReturn(mock(Task.class));

            reportService.createReport(adminMember, 1L, startDate, endDate);

            verify(reportDeleteService, never()).deleteExistingReport(any(), any(), any(), any());
        }

        @Test
        @DisplayName("직전 리포트가 생성 완료 상태면 그 ID를 previousReportId로 Kafka에 전달한다")
        void createReport_passesLatestReportIdAsPrevious() {
            Video video = Video.builder().id(1L).build();
            Report previousReport = Report.builder().id(7L).video(video).build();

            given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
            given(videoRepository.existsById(1L)).willReturn(true);
            given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
            given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                    .willReturn(Optional.of(previousReport));
            given(taskRepository.findByReportId(7L))
                    .willReturn(Optional.of(taskWithStatus(TaskStatus.COMPLETED, TaskStatus.COMPLETED, TaskStatus.COMPLETED)));
            given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
            given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
            given(reportRepository.save(any())).willReturn(Report.builder().id(10L).video(video).build());
            given(taskRepository.save(any())).willReturn(mock(Task.class));

            reportService.createReport(adminMember, 1L, startDate, endDate);

            ArgumentCaptor<ReportPublishCommand> captor = ArgumentCaptor.forClass(ReportPublishCommand.class);
            verify(kafkaMessageProducer).sendReportMessagesAfterCommit(captor.capture());
            assertThat(captor.getValue().previousReportId()).isEqualTo(7L);
        }

        @Test
        @DisplayName("리포트 생성 시 요청 기간(startDate/endDate)이 저장 엔티티에 반영된다")
        void createReport_persistsRequestedPeriod() {
            Video video = Video.builder().id(1L).build();

            given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
            given(videoRepository.existsById(1L)).willReturn(true);
            given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
            given(reportRepository.findFirstByVideo_IdAndVideo_Channel_Member_IdOrderByCreatedAtDesc(1L, adminMember.getId()))
                    .willReturn(Optional.empty());
            given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
            given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
            given(reportRepository.save(any())).willReturn(Report.builder().id(10L).video(video).build());
            given(taskRepository.save(any())).willReturn(mock(Task.class));

            reportService.createReport(adminMember, 1L, startDate, endDate);

            ArgumentCaptor<Report> captor = ArgumentCaptor.forClass(Report.class);
            verify(reportRepository).save(captor.capture());
            assertThat(captor.getValue().getStartDate()).isEqualTo(startDate);
            assertThat(captor.getValue().getEndDate()).isEqualTo(endDate);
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
                    new ListItemFixture(1L, LocalDateTime.of(2026, 4, 1, 10, 0), startDate, endDate),
                    new ListItemFixture(2L, LocalDateTime.of(2026, 3, 1, 10, 0), startDate, endDate)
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
