package channeling.be.domain.report.application;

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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class ReportServiceImplTest {

    @InjectMocks
    private ReportServiceImpl reportService;

    @Mock private TaskRepository taskRepository;
    @Mock private ReportRepository reportRepository;
    @Mock private VideoRepository videoRepository;
    @Mock private RedisUtil redisUtil;
    @Mock private ReportDeleteService reportDeleteService;
    @Mock private channeling.be.domain.channel.domain.repository.ChannelRepository channelRepository;
    @Mock private channeling.be.domain.log.repository.ReportLogRepository reportLogRepository;
    @Mock private KafkaMessageProducer kafkaMessageProducer;
    @Mock private channeling.be.domain.comment.domain.repository.CommentRepository commentRepository;

    private Member adminMember;
    private final LocalDate startDate = LocalDate.of(2026, 3, 1);
    private final LocalDate endDate = LocalDate.of(2026, 4, 1);

    @BeforeEach
    void setUp() {
        adminMember = Member.builder()
                .id(1L)
                .plan(SubscriptionPlan.ADMIN)
                .build();
    }

    private Task taskWithStatus(TaskStatus overview, TaskStatus analysis, TaskStatus idea) {
        return Task.builder()
                .overviewStatus(overview)
                .analysisStatus(analysis)
                .ideaStatus(idea)
                .build();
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
