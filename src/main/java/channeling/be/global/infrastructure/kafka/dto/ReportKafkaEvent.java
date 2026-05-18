package channeling.be.global.infrastructure.kafka.dto;

public record ReportKafkaEvent(
        Long taskId,
        Long reportId,
        String googleAccessToken,
        Long userId,
        String startDate,
        String endDate,
        Long previousReportId
) {
}
