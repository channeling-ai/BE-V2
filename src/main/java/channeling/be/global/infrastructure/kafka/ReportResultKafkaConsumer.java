package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.task.domain.Task;
import channeling.be.domain.task.domain.repository.TaskRepository;
import channeling.be.global.infrastructure.kafka.dto.ReportResultMessage;
import channeling.be.global.infrastructure.redis.RedisPublishEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
public class ReportResultKafkaConsumer {

    private static final String STEP_OVERVIEW = "overview";
    private static final String STEP_ANALYSIS = "analysis";

    private final TaskRepository taskRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    @KafkaListener(
            topics = "${spring.kafka.topic.report-result}",
            groupId = "channeling-be-report-result",
            containerFactory = "reportResultListenerContainerFactory"
    )
    public void consume(ReportResultMessage message) {


        log.info("리포트 결과 수신 - taskId: {}, reportId: {}, step: {}, success: {}",
                message.getTaskId(), message.getReportId(), message.getStep(), message.isSuccess());

        Task task = taskRepository.findByIdFetchWithReportAndMember(message.getTaskId())
                .orElseGet(() -> {
                    log.error("Task를 찾을 수 없음 - taskId: {}", message.getTaskId());
                    return null;
                });

        if (task == null) return;

        Long userId = task.getReport().getVideo().getChannel().getMember().getId();
        String step = message.getStep();

        log.info("페이로드 확인 - step: {}, overview: {}, analysis: {}",
                step, message.getOverview(), message.getAnalysis());

        if (message.isSuccess()) {
            handleSuccess(message, task, step, userId);
        } else {
            handleFailure(task.getId(), step, userId);
        }
    }

    private void handleSuccess(ReportResultMessage message, Task task, String step, Long userId) {
//        switch (step) {
//            case STEP_OVERVIEW -> {
//                taskRepository.completeOverviewStatus(task.getId());
//                task.getReport().updateOverview(message.getOverview());
//            }
//            case STEP_ANALYSIS -> {
//                taskRepository.completeAnalysisStatus(task.getId());
//                task.getReport().updateAnalysis(message.getAnalysis());
//            }
//            default -> log.warn("알 수 없는 step - taskId: {}, step: {}", task.getId(), step);
//        }

        eventPublisher.publishEvent(new RedisPublishEvent(userId, step, true));
    }

    private void handleFailure(Long taskId, String step, Long userId) {
        switch (step) {
            case STEP_OVERVIEW -> taskRepository.failOverviewStatus(taskId);
            case STEP_ANALYSIS -> taskRepository.failAnalysisStatus(taskId);
            default -> log.warn("알 수 없는 step - taskId: {}, step: {}", taskId, step);
        }

        eventPublisher.publishEvent(new RedisPublishEvent(userId, step, false));
    }
}
