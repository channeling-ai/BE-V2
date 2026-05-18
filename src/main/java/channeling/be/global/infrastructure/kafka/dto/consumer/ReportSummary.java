package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

// 리포트 요약 (overview_summary / retention_summary / seo_summary 공통)
public record ReportSummary(String title, String content, String tag) {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(this);
        } catch (JsonProcessingException e) {
            return null;
        }
    }
}
