package channeling.be.global.infrastructure.kafka.dto.producer;

import java.time.LocalDate;

public record ReportPublishCommand(
        Long taskId,
        Long reportId,
        String googleAccessToken,
        Long userId,
        LocalDate startDate,
        LocalDate endDate,
        Long previousReportId
) {}
