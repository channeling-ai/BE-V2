package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.comment.domain.Comment;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.comment.domain.repository.CommentRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.domain.Report;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.domain.video.domain.Video;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReportResultKafkaConsumerTest {

    @InjectMocks
    private ReportResultKafkaConsumer consumer;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private ReportRepository reportRepository;

    @Mock
    private CommentRepository commentRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    private Task task;
    private Report report;
    private Member member;

    @BeforeEach
    void setUp() {
        member = mock(Member.class);
        lenient().when(member.getId()).thenReturn(1L);

        Channel channel = mock(Channel.class);
        lenient().when(channel.getMember()).thenReturn(member);

        Video video = mock(Video.class);
        lenient().when(video.getChannel()).thenReturn(channel);

        report = spy(Report.builder().build());

        task = mock(Task.class);
        lenient().when(task.getId()).thenReturn(10L);
        lenient().when(task.getReport()).thenReturn(report);
        lenient().when(report.getVideo()).thenReturn(video);
    }

    private ReportResultMessage buildMessage(String step, boolean success, String resultJson) throws Exception {
        JsonNode result = success ? objectMapper.readTree(resultJson) : null;
        return new ReportResultMessage(success, 10L, 1L, step, result);
    }

    @Test
    @DisplayName("overview 성공 메시지 수신 시 report, task가 업데이트되고 comments가 저장된다")
    void consume_overviewSuccess_updatesReportAndSavesComments() throws Exception {
        String resultJson = """
                {
                  "summary": [{"time": "0:00", "title": "intro", "content": "시작"}],
                  "metrics": {
                    "view": 1000, "view_channel_avg": 800.0,
                    "like_count": 50, "like_channel_avg": 40.0,
                    "comment_count": 30, "comment_channel_avg": 25.0,
                    "concept": 80, "seo": 75, "revisit": 60.0
                  },
                  "comment_analysis": {
                    "total_comment_count": 200,
                    "positive_count": 100, "negative_count": 20,
                    "neutral_count": 50, "advice_count": 30,
                    "positive_pct": 50.0, "negative_pct": 10.0,
                    "neutral_pct": 25.0, "advice_pct": 15.0,
                    "representative_comments": [
                      {"category": "positive", "content": "좋아요", "author": "user1", "published_at": "2024-01-01", "like_count": 10}
                    ],
                    "category_summaries": {"positive": "긍정요약", "negative": "부정요약", "neutral": "중립요약", "advice": "조언요약"}
                  },
                  "overview_summary": {"title": "개요제목", "content": "개요내용", "tag": "tag1"},
                  "seo_summary": {"title": "seo제목", "content": "seo내용", "tag": "seo"}
                }
                """;

        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));
        given(commentRepository.existsByReportId(any())).willReturn(false);

        consumer.consume(buildMessage("overview", true, resultJson));

        verify(report).updateOverview(
                any(), anyLong(), any(), anyLong(), any(), anyLong(), any(),
                any(), any(), any(), anyLong(),
                anyLong(), anyLong(), anyLong(), anyLong(),
                any(), any(), any(), any(),
                any(), any(), any()
        );

        ArgumentCaptor<List<Comment>> captor = ArgumentCaptor.forClass(List.class);
        verify(commentRepository).saveAll(captor.capture());
        List<Comment> savedComments = captor.getValue();
        assertThat(savedComments).hasSize(1);
        assertThat(savedComments.get(0).getCommentType()).isEqualTo(CommentType.POSITIVE);
        assertThat(savedComments.get(0).getContent()).isEqualTo("좋아요");
        assertThat(savedComments.get(0).getAuthor()).isEqualTo("user1");
        assertThat(savedComments.get(0).isRepresentative()).isTrue();

        verify(taskRepository).completeOverviewStatus(10L);
        verify(taskRepository, never()).completeAnalysisStatus(anyLong());
        verify(eventPublisher).publishEvent(any(RedisPublishEvent.class));
    }

    @Test
    @DisplayName("overview 1차 결과(요약·리뷰 미포함) 수신 시 metrics와 comments는 정상 저장된다")
    void consume_overviewSuccess_withoutSummaryFields_metricsAndCommentsSaved() throws Exception {
        String resultJson = """
                {
                  "summary": [],
                  "metrics": {
                    "view": 100, "view_channel_avg": 80.0,
                    "like_count": 5, "like_channel_avg": 4.0,
                    "comment_count": 3, "comment_channel_avg": 2.0,
                    "concept": 70, "seo": 65, "revisit": 50.0
                  },
                  "comment_analysis": {
                    "total_comment_count": 10,
                    "positive_count": 5, "negative_count": 1,
                    "neutral_count": 2, "advice_count": 2,
                    "positive_pct": 50.0, "negative_pct": 10.0,
                    "neutral_pct": 20.0, "advice_pct": 20.0,
                    "representative_comments": [],
                    "category_summaries": {}
                  },
                  "overview_summary": {"title": "제목", "content": "내용", "tag": "t"}
                }
                """;

        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));
        given(commentRepository.existsByReportId(any())).willReturn(false);

        consumer.consume(buildMessage("overview", true, resultJson));

        // representative_comments가 빈 배열 → saveAll(emptyList) 호출됨
        ArgumentCaptor<List<Comment>> captor = ArgumentCaptor.forClass(List.class);
        verify(commentRepository).saveAll(captor.capture());
        assertThat(captor.getValue()).isEmpty();
        verify(taskRepository).completeOverviewStatus(10L);
    }

    @Test
    @DisplayName("overview 실패 메시지 수신 시 overviewStatus가 FAILED로 변경된다")
    void consume_overviewFailure_setsFailedStatus() throws Exception {
        ReportResultMessage message = new ReportResultMessage(false, 10L, 1L, "overview", null);
        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));

        consumer.consume(message);

        verify(taskRepository).failOverviewStatus(10L);
        verify(taskRepository, never()).completeOverviewStatus(anyLong());
        verify(commentRepository, never()).saveAll(any());
        verify(eventPublisher).publishEvent(any(RedisPublishEvent.class));
    }

    @Test
    @DisplayName("analysis 실패 메시지 수신 시 analysisStatus가 FAILED로 변경된다")
    void consume_analysisFailure_setsFailedStatus() throws Exception {
        ReportResultMessage message = new ReportResultMessage(false, 10L, 1L, "analysis", null);
        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));

        consumer.consume(message);

        verify(taskRepository).failAnalysisStatus(10L);
        verify(eventPublisher).publishEvent(any(RedisPublishEvent.class));
    }

    @Test
    @DisplayName("Task를 찾을 수 없으면 아무 처리도 하지 않는다")
    void consume_taskNotFound_noAction() throws Exception {
        JsonNode result = objectMapper.readTree("{}");
        ReportResultMessage message = new ReportResultMessage(true, 99L, 1L, "overview", result);
        given(taskRepository.findByIdFetchWithReportAndMember(99L)).willReturn(Optional.empty());

        consumer.consume(message);

        verify(reportRepository, never()).save(any());
        verify(commentRepository, never()).saveAll(any());
        verify(eventPublisher, never()).publishEvent(any());
    }

    @Test
    @DisplayName("알 수 없는 step이면 실패 처리나 완료 처리를 하지 않는다")
    void consume_unknownStep_noStatusUpdate() throws Exception {
        String resultJson = "{}";
        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));

        consumer.consume(buildMessage("unknown_step", true, resultJson));

        verify(taskRepository, never()).completeOverviewStatus(anyLong());
        verify(taskRepository, never()).completeAnalysisStatus(anyLong());
        // 성공 이벤트는 step에 관계없이 발행됨
        verify(eventPublisher).publishEvent(any(RedisPublishEvent.class));
    }

    @Test
    @DisplayName("representative_comments의 category가 알 수 없으면 NEUTRAL로 매핑된다")
    void consume_unknownCategory_mappedToNeutral() throws Exception {
        String resultJson = """
                {
                  "summary": [],
                  "metrics": {
                    "view": 100, "view_channel_avg": 80.0,
                    "like_count": 5, "like_channel_avg": 4.0,
                    "comment_count": 3, "comment_channel_avg": 2.0,
                    "concept": 70, "seo": 65, "revisit": 50.0
                  },
                  "comment_analysis": {
                    "total_comment_count": 10,
                    "positive_count": 5, "negative_count": 1,
                    "neutral_count": 2, "advice_count": 2,
                    "positive_pct": 50.0, "negative_pct": 10.0,
                    "neutral_pct": 20.0, "advice_pct": 20.0,
                    "representative_comments": [
                      {"category": "unknown_type", "content": "모름", "author": "anon", "published_at": null, "like_count": 0}
                    ],
                    "category_summaries": {}
                  },
                  "overview_summary": {"title": "t", "content": "c", "tag": "g"}
                }
                """;

        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));
        given(commentRepository.existsByReportId(any())).willReturn(false);

        consumer.consume(buildMessage("overview", true, resultJson));

        ArgumentCaptor<List<Comment>> captor = ArgumentCaptor.forClass(List.class);
        verify(commentRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getCommentType()).isEqualTo(CommentType.NEUTRAL);
    }

    @Test
    @DisplayName("overview 저장 중 예외가 발생하면 RuntimeException이 전파된다")
    void consume_overviewSuccess_saveFails_throwsException() throws Exception {
        String resultJson = """
                {
                  "summary": [],
                  "metrics": {
                    "view": 100, "view_channel_avg": 80.0,
                    "like_count": 5, "like_channel_avg": 4.0,
                    "comment_count": 3, "comment_channel_avg": 2.0,
                    "concept": 70, "seo": 65, "revisit": 50.0
                  },
                  "comment_analysis": {
                    "total_comment_count": 10,
                    "positive_count": 5, "negative_count": 1,
                    "neutral_count": 2, "advice_count": 2,
                    "positive_pct": 50.0, "negative_pct": 10.0,
                    "neutral_pct": 20.0, "advice_pct": 20.0,
                    "representative_comments": [
                      {"category": "positive", "content": "좋아요", "author": "user1", "published_at": "2024-01-01", "like_count": 10}
                    ],
                    "category_summaries": {}
                  },
                  "overview_summary": {"title": "t", "content": "c", "tag": "g"}
                }
                """;

        given(taskRepository.findByIdFetchWithReportAndMember(10L)).willReturn(Optional.of(task));
        given(commentRepository.existsByReportId(any())).willReturn(false);
        given(commentRepository.saveAll(any())).willThrow(new RuntimeException("DB 저장 실패"));

        assertThatThrownBy(() -> consumer.consume(buildMessage("overview", true, resultJson)))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("분석 결과 처리 실패");

        verify(taskRepository, never()).completeOverviewStatus(anyLong());
    }
}
