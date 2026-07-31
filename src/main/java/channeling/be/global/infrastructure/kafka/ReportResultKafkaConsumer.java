package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.comment.domain.Comment;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.comment.domain.repository.CommentRepository;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.AnalysisPayload;
import channeling.be.global.infrastructure.kafka.dto.consumer.OverviewPayload;
import channeling.be.global.infrastructure.kafka.dto.consumer.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultKafkaConsumer {

    private static final String STEP_OVERVIEW = "overview";
    private static final String STEP_ANALYSIS = "analysis";

    private final TaskRepository taskRepository;
    private final CommentRepository commentRepository;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @KafkaListener(
            topics = "${spring.kafka.topic.report-result}",
            groupId = "channeling-be-report-result",
            containerFactory = "reportResultListenerContainerFactory"
    )
    public void consume(ReportResultMessage message) {

        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        log.info("📨 Kafka 메시지 수신");
        log.info("   success={}, taskId={}, reportId={}, step={}",
                message.success(), message.taskId(), message.reportId(), message.step());
        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        Task task = taskRepository.findByIdFetchWithReportAndMember(message.taskId())
                .orElseGet(() -> {
                    log.error("Task를 찾을 수 없음 - taskId: {}", message.taskId());
                    return null;
                });

        if (task == null) return;

        Long userId = task.getReport().getVideo().getChannel().getMember().getId();
        String step = message.step();

        if (message.success()) {
            handleSuccess(message, task, step, userId);
        } else {
            handleFailure(task.getId(), step, userId, task.getReport().getId());
        }
    }

    private void handleSuccess(ReportResultMessage message, Task task, String step, Long userId) {
        try {
            switch (step) {
                case STEP_OVERVIEW -> handleOverviewSuccess(message, task);
                case STEP_ANALYSIS -> handleAnalysisSuccess(message, task);
                default -> log.warn("알 수 없는 step - taskId: {}, step: {}", task.getId(), step);
            }
        } catch (Exception e) {
            throw new RuntimeException("분석 결과 처리 실패", e);
        }

        log.info("분석 결과 저장 완료 - taskId: {}, step: {}", task.getId(), step);
        eventPublisher.publishEvent(new RedisPublishEvent(userId, step, true, task.getReport().getId()));

        // 요약 3종(overview/seo/retention)이 모두 채워지면 프론트에 별도 알림 (메시지 1회 발행)
        var report = task.getReport();
        if (report.getOverviewSummary() != null
                && report.getSeoSummary() != null
                && report.getAnalysisSummary() != null) {
            eventPublisher.publishEvent(new RedisPublishEvent(userId, "summary", true, report.getId()));
        }
    }



    private void handleFailure(Long taskId, String step, Long userId, Long reportId) {
        log.warn("AI 서버 실패 응답 수신 - taskId: {}, step: {}", taskId, step);
        switch (step) {
            case STEP_OVERVIEW -> taskRepository.failOverviewStatus(taskId);
            case STEP_ANALYSIS -> taskRepository.failAnalysisStatus(taskId);
            default -> log.warn("알 수 없는 step - taskId: {}, step: {}", taskId, step);
        }

        eventPublisher.publishEvent(new RedisPublishEvent(userId, step, false, reportId));
    }


    private void handleOverviewSuccess(ReportResultMessage message, Task task) throws Exception {
        OverviewPayload result = objectMapper.treeToValue(message.result(), OverviewPayload.class);
        OverviewPayload.MetricsPayload m = result.metrics();
        OverviewPayload.CommentAnalysisPayload ca = result.commentAnalysis();

        String overviewSummaryJson = result.overviewSummary() != null
                ? result.overviewSummary().toJson() : null;
        String seoSummaryJson = result.seoSummary() != null
                ? result.seoSummary().toJson() : null;
        String commentSummaryJson = ca.categorySummaries() != null
                ? objectMapper.writeValueAsString(ca.categorySummaries()) : null;
        String summaryJson = result.summary() != null
                ? objectMapper.writeValueAsString(result.summary()) : null;

        task.getReport().updateOverview(
                summaryJson,
                m.view(), m.viewChannelAvg(),
                m.likeCount(), m.likeChannelAvg(),
                m.commentCount(), m.commentChannelAvg(),
                m.concept(), m.seo(),
                m.revisit() != null ? m.revisit().intValue() : null,
                ca.totalCommentCount(),
                ca.positiveCount(), ca.negativeCount(),
                ca.neutralCount(), ca.adviceCount(),
                ca.positivePct(), ca.negativePct(),
                ca.neutralPct(), ca.advicePct(),
                commentSummaryJson, overviewSummaryJson, seoSummaryJson
        );

        if (ca.representativeComments() != null && !commentRepository.existsByReportId(task.getReport().getId())) {
            List<Comment> comments = ca.representativeComments().stream()
                    .map(rc -> Comment.builder()
                            .report(task.getReport())
                            .commentType(mapCategory(rc.category()))
                            .content(rc.content())
                            .author(rc.author())
                            .authorProfileImageUrl(rc.authorProfileImageUrl())
                            .likeCount(rc.likeCount())
                            .publishedAt(parsePublishedAt(rc.publishedAt()))
                            .representative(true)
                            .build())
                    .collect(Collectors.toList());
            commentRepository.saveAll(comments);
        }

        taskRepository.completeOverviewStatus(task.getId());
    }


    private void handleAnalysisSuccess(ReportResultMessage message, Task task) throws Exception {
        taskRepository.completeAnalysisStatus(task.getId());
        AnalysisPayload result = objectMapper.treeToValue(message.result(), AnalysisPayload.class);
        AnalysisPayload.ViewerRetentionAnalysis retention = result.viewerRetentionAnalysis();
        String retentionGraphJson = objectMapper.writeValueAsString(retention.retentionGraph());

        Map<String, Object> leaveMap = new LinkedHashMap<>();
        leaveMap.put("criticalSection", retention.criticalSection());
        leaveMap.put("causes", retention.causes());
        leaveMap.put("improvements", retention.improvements());
        leaveMap.put("expectedEffect", retention.expectedEffect());
        String leaveAnalyzeJson = objectMapper.writeValueAsString(leaveMap);

        String optimizationJson = objectMapper.writeValueAsString(result.algorithmOptimization());

        String analysisSummaryJson = result.analysisSummary() != null
                ? result.analysisSummary().toJson() : null;

        task.getReport().updateAnalysis(leaveAnalyzeJson, optimizationJson, retentionGraphJson, analysisSummaryJson);
    }

    /** YouTube 값 RFC3339(예: 2026-07-31T12:00:00Z) 문자열을 UTC LocalDateTime으로 변환한다. */
    private LocalDateTime parsePublishedAt(String publishedAt) {
        if (publishedAt == null || publishedAt.isBlank()) return null;
        try {
            return OffsetDateTime.parse(publishedAt).withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
        } catch (DateTimeParseException e) {
            log.warn("댓글 published_at 파싱 실패: {}", publishedAt);
            return null;
        }
    }

    private CommentType mapCategory(String category) {
        return switch (category.toLowerCase()) {
            case "positive" -> CommentType.POSITIVE;
            case "negative" -> CommentType.NEGATIVE;
            case "neutral"  -> CommentType.NEUTRAL;
            case "advice"   -> CommentType.ADVICE_OPINION;
            default -> {
                log.warn("알 수 없는 댓글 카테고리: {}", category);
                yield CommentType.NEUTRAL;
            }
        };
    }
}
