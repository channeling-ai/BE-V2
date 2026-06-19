package channeling.be.global.infrastructure.kafka.dto.consumer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ReportSummaryTest {

    @Test
    @DisplayName("toJson()이 올바른 JSON 문자열을 반환한다")
    void toJson_returnsValidJson() {
        ReportSummary summary = new ReportSummary("제목", "내용", "태그");

        String json = summary.toJson();

        assertThat(json).isNotNull();
        assertThat(json).contains("\"title\":\"제목\"");
        assertThat(json).contains("\"content\":\"내용\"");
        assertThat(json).contains("\"tag\":\"태그\"");
    }

    @Test
    @DisplayName("필드가 null이어도 toJson()은 null을 반환하지 않는다")
    void toJson_withNullFields_returnsJsonWithNulls() {
        ReportSummary summary = new ReportSummary(null, null, null);

        String json = summary.toJson();

        assertThat(json).isNotNull();
        assertThat(json).contains("null");
    }
}
