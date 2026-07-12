package channeling.be.domain.feedback.presentation;

import io.swagger.v3.oas.annotations.media.Schema;

public class FeedbackResDto {

    @Schema(name = "CreateFeedbackResDto", description = "피드백 등록 응답 DTO")
    public record CreateFeedbackResDto(
            @Schema(description = "생성된 피드백 ID", example = "1")
            Long feedbackId
    ) {}
}
