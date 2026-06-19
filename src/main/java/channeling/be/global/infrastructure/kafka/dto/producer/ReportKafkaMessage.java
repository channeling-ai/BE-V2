package channeling.be.global.infrastructure.kafka.dto.producer;

import channeling.be.domain.report.domain.ReportStep;
import com.fasterxml.jackson.annotation.JsonProperty;

// Spring → FastAPI Kafka 요청 메시지 (overview-topic-v2 / analysis-topic-v2)
public record ReportKafkaMessage(
        @JsonProperty("task_id")             Long taskId,
        @JsonProperty("report_id")           Long reportId,
        @JsonProperty("step")                ReportStep step,
        @JsonProperty("google_access_token") String googleAccessToken,
        @JsonProperty("skip_vector_save")    boolean skipVectorSave,
        @JsonProperty("start_date")          String startDate,
        @JsonProperty("end_date")            String endDate,
        @JsonProperty("previous_report_id") Long previousReportId
) {}
