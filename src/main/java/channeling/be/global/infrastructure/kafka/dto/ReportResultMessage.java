package channeling.be.global.infrastructure.kafka.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor
public class ReportResultMessage {

    @JsonProperty("is_success")
    private boolean success;

    @JsonProperty("task_id")
    private Long taskId;

    @JsonProperty("report_id")
    private Long reportId;

    @JsonProperty("step")
    private String step;

    private OverviewResultPayload overview;

    private AnalysisResultPayload analysis;

    private CommentResultPayload comment;
}
