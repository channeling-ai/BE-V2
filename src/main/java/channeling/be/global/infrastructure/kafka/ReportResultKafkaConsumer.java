package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.AlgorithmOptimizationPayload;
import channeling.be.global.infrastructure.kafka.dto.AnalysisResultPayload;
import channeling.be.global.infrastructure.kafka.dto.ReportResultMessage;
import channeling.be.global.infrastructure.kafka.dto.ViewerRetentionAnalysisPayload;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultKafkaConsumer {

    private static final String STEP_OVERVIEW = "overview";
    private static final String STEP_ANALYSIS = "analysis";

    private final TaskRepository taskRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ObjectMapper objectMapper;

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
                message.isSuccess(), message.getTaskId(), message.getReportId(), message.getStep());

        if (message.getResult() != null) {
            logAnalysisResult(message.getResult());
        } else {
            log.warn("   ⚠️  result 페이로드 없음 (null)");
        }

        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        Task task = taskRepository.findByIdFetchWithReportAndMember(message.getTaskId())
                .orElseGet(() -> {
                    log.error("Task를 찾을 수 없음 - taskId: {}", message.getTaskId());
                    return null;
                });

        if (task == null) return;

        Long userId = task.getReport().getVideo().getChannel().getMember().getId();
        String step = message.getStep();

        if (message.isSuccess()) {
            handleSuccess(message, task, step, userId);
        } else {
            handleFailure(task.getId(), step, userId, message.getReportId());
        }
    }

    private void logAnalysisResult(AnalysisResultPayload result) {
        log.info("   📊 분석 결과 (reportId={})", result.getReportId());

        ViewerRetentionAnalysisPayload retention = result.getViewerRetentionAnalysis();
        if (retention != null) {
            ViewerRetentionAnalysisPayload.CriticalSection section = retention.getCriticalSection();
            log.info("   ├─ 시청자 이탈 분석");
            if (section != null) {
                log.info("   │   ├─ 이탈 구간: {} ~ {} ({}초)",
                        section.getStartTime(), section.getEndTime(), section.getDuration());
            }
            List<ViewerRetentionAnalysisPayload.RetentionPoint> graph = retention.getRetentionGraph();
            log.info("   │   ├─ retention graph: {}개 지점", graph != null ? graph.size() : 0);
            if (graph != null && !graph.isEmpty()) {
                for (int i = 0; i < graph.size(); i++) {
                    ViewerRetentionAnalysisPayload.RetentionPoint p = graph.get(i);
                    log.info("   │   │   [{}/{}] time=\"{}\", retentionRate={}%",
                            i + 1, graph.size(), p.getTime(), p.getRetentionRate());
                }
            }
            log.info("   │   ├─ 원인: {}개", retention.getCauses() != null ? retention.getCauses().size() : 0);
            log.info("   │   ├─ 개선안: {}개", retention.getImprovements() != null ? retention.getImprovements().size() : 0);
            log.info("   │   └─ 기대효과: {}",
                    retention.getExpectedEffect() != null
                            ? retention.getExpectedEffect().substring(0, Math.min(50, retention.getExpectedEffect().length())) + "..."
                            : "없음");
        }

        AlgorithmOptimizationPayload optimization = result.getAlgorithmOptimization();
        if (optimization != null) {
            List<AlgorithmOptimizationPayload.CategoryAnalysis> categories = optimization.getCategoryList();
            log.info("   └─ 알고리즘 최적화");
            if (categories != null) {
                for (AlgorithmOptimizationPayload.CategoryAnalysis cat : categories) {
                    log.info("       ├─ [{}] score={}, grade={}, issues={}개",
                            cat.getCategory(), cat.getScore(), cat.getGrade(),
                            cat.getIssues() != null ? cat.getIssues().size() : 0);
                }
            }
            log.info("       └─ 추가 제안: {}개",
                    optimization.getAdditionalSuggestions() != null
                            ? optimization.getAdditionalSuggestions().size() : 0);
        }
    }

    private void handleSuccess(ReportResultMessage message, Task task, String step, Long userId) {
        switch (step) {
            case STEP_OVERVIEW -> {
                taskRepository.completeOverviewStatus(task.getId());
                task.getReport().updateOverview(message.getOverview());
            }
            case STEP_ANALYSIS -> {
                taskRepository.completeAnalysisStatus(task.getId());
                AnalysisResultPayload result = message.getResult();
                ViewerRetentionAnalysisPayload retention = result.getViewerRetentionAnalysis();
                try {
                    String retentionGraphJson = objectMapper.writeValueAsString(retention.getRetentionGraph());

                    Map<String, Object> leaveMap = new LinkedHashMap<>();
                    leaveMap.put("criticalSection", retention.getCriticalSection());
                    leaveMap.put("causes", retention.getCauses());
                    leaveMap.put("improvements", retention.getImprovements());
                    leaveMap.put("expectedEffect", retention.getExpectedEffect());
                    String leaveAnalyzeJson = objectMapper.writeValueAsString(leaveMap);

                    String optimizationJson = objectMapper.writeValueAsString(result.getAlgorithmOptimization());

                    task.getReport().updateAnalysis(leaveAnalyzeJson, optimizationJson, retentionGraphJson);
                } catch (JsonProcessingException e) {
                    throw new RuntimeException("Analysis 결과 직렬화 실패", e);
                }
            }
            default -> log.warn("알 수 없는 step - taskId: {}, step: {}", task.getId(), step);
        }

        log.info("분석 결과 저장 완료 - taskId: {}, step: {}", task.getId(), step);
        eventPublisher.publishEvent(new RedisPublishEvent(userId, step, true, task.getReport().getId()));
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
}
