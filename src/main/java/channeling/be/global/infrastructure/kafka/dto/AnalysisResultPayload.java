package channeling.be.global.infrastructure.kafka.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Getter
@NoArgsConstructor
@ToString
public class AnalysisResultPayload {

    @JsonProperty("viewer_retention")
    private String viewerRetention;

    private String optimization;
}
