package channeling.be.domain.report.presentation;


import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public class ReportReqDto {
    @Schema(name = "CreateReportRequest", description = "리포트 생성 요청 DTO")
    public record createReport(
            @Schema(description = "분석 대상 비디오 ID", example = "1")
            @NotNull(message = "videoId는 null이어서는 안됩니다.")
            Long videoId,
            @Schema(description = "리포트 기준 시작 일자", example = "2026-03-01")
            @NotNull(message = "startDate는 null이어서는 안됩니다.")
            LocalDate startDate,
            @Schema(description = "리포트 기준 종료 일자", example = "2026-04-01")
            @NotNull(message = "endDate는 null이어서는 안됩니다.")
            LocalDate endDate
    ) {
        @AssertTrue(message = "startDate는 endDate보다 이후일 수 없습니다.")
        @Schema(hidden = true)
        boolean isDateRangeValid() {
            return startDate == null || endDate == null || !startDate.isAfter(endDate);
        }
    }
}
