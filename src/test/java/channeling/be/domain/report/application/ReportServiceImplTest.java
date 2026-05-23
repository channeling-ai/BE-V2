package channeling.be.domain.report.application;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.domain.video.domain.repository.VideoRepository;
import channeling.be.global.infrastructure.redis.RedisUtil;
import channeling.be.response.exception.handler.ReportHandler;
import channeling.be.response.exception.handler.VideoHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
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
    @Mock private channeling.be.global.infrastructure.kafka.KafkaMessageProducer kafkaMessageProducer;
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

    // ── createReport ──────────────────────────────────────────────

    @Test
    @DisplayName("PENDING 태스크가 존재하면 리포트 생성 요청을 거절한다")
    void createReport_pendingTaskExists_throws() {
        given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
        given(taskRepository.findPendingByVideoAndMember(1L, adminMember.getId()))
                .willReturn(Optional.of(mock(Task.class)));

        assertThatThrownBy(() -> reportService.createReport(adminMember, 1L, startDate, endDate))
                .isInstanceOf(ReportHandler.class);
    }

    @Test
    @DisplayName("정상 리포트 생성 시 기존 리포트 삭제가 호출되지 않는다")
    void createReport_doesNotDeleteExistingReport() {
        Video video = Video.builder().id(1L).build();

        given(redisUtil.setIfAbsent(any(), any(), anyLong())).willReturn(true);
        given(taskRepository.findPendingByVideoAndMember(anyLong(), anyLong())).willReturn(Optional.empty());
        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(redisUtil.getGoogleAccessTokenExpire(adminMember.getId())).willReturn(300L);
        given(redisUtil.getGoogleAccessToken(adminMember.getId())).willReturn("token");
        given(reportRepository.save(any())).willReturn(Report.builder().id(10L).video(video).build());
        given(taskRepository.save(any())).willReturn(mock(Task.class));

        reportService.createReport(adminMember, 1L, startDate, endDate);

        verify(reportDeleteService, never()).deleteExistingReport(any(), any(), any(), any());
    }

    // ── getReportListByVideo ───────────────────────────────────────

    @Test
    @DisplayName("존재하지 않는 영상 ID로 조회하면 예외가 발생한다")
    void getReportListByVideo_videoNotFound_throws() {
        given(videoRepository.existsById(99L)).willReturn(false);

        assertThatThrownBy(() -> reportService.getReportListByVideo(adminMember, 99L))
                .isInstanceOf(VideoHandler.class);
    }

    @Test
    @DisplayName("영상의 소유자가 아니면 예외가 발생한다")
    void getReportListByVideo_notOwner_throws() {
        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.empty());

        assertThatThrownBy(() -> reportService.getReportListByVideo(adminMember, 1L))
                .isInstanceOf(VideoHandler.class);
    }

    @Test
    @DisplayName("리포트 리스트 조회 시 totalReportCount와 리스트를 올바르게 반환한다")
    void getReportListByVideo_success() {
        Video video = Video.builder().id(1L).build();
        List<Report> reports = List.of(
                Report.builder().id(1L).video(video).startDate(startDate).endDate(endDate).build(),
                Report.builder().id(2L).video(video).startDate(startDate).endDate(endDate).build()
        );

        given(videoRepository.existsById(1L)).willReturn(true);
        given(videoRepository.findByIdWithMemberId(1L, adminMember.getId())).willReturn(Optional.of(video));
        given(reportRepository.findAllByVideoAndMember(1L, adminMember.getId())).willReturn(reports);

        ReportResDto.ReportListRes result = reportService.getReportListByVideo(adminMember, 1L);

        assertThat(result.totalReportCount()).isEqualTo(2);
        assertThat(result.reportList()).hasSize(2);
        assertThat(result.reportList().get(0).reportId()).isEqualTo(1L);
    }
}
