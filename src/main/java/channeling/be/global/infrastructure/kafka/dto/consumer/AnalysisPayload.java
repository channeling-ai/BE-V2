package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

public record AnalysisPayload(
        @JsonProperty("reportId") Long reportId,
        @JsonProperty("viewerRetentionAnalysis") ViewerRetentionAnalysis viewerRetentionAnalysis,
        @JsonProperty("algorithmOptimization") AlgorithmOptimization algorithmOptimization,
        @JsonProperty("analysisSummary") ReportSummary analysisSummary
) {

    public record ViewerRetentionAnalysis(
            @JsonProperty("criticalSection") CriticalSection criticalSection,
            @JsonProperty("retentionGraph") List<RetentionPoint> retentionGraph,
            List<AnalysisItem> causes,
            List<AnalysisItem> improvements,
            @JsonProperty("expectedEffect") String expectedEffect
    ) {}

    public record CriticalSection(
            @JsonProperty("startTime") String startTime,
            @JsonProperty("endTime") String endTime,
            int duration
    ) {}

    public record RetentionPoint(
            String time,
            @JsonProperty("retentionRate") int retentionRate
    ) {}

    public record AnalysisItem(
            String title,
            String description
    ) {}

    public record AlgorithmOptimization(
            @JsonProperty("categoryList") List<CategoryAnalysis> categoryList,
            @JsonProperty("additionalSuggestions") List<String> additionalSuggestions
    ) {}

    public record CategoryAnalysis(
            String category,
            int score,
            String grade,
            List<Issue> issues
    ) {}

    public record Issue(
            String type,
            String content,
            String examples
    ) {}
}
