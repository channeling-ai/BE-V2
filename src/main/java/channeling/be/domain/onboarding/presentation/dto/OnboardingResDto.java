package channeling.be.domain.onboarding.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

public class OnboardingResDto {

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CompleteOnboardingResDto {
        @Schema(description = "채널 ID", example = "1")
        private Long channelId;

        @Schema(description = "저장된 채널 타겟", example = "20대 직장인 브이로거")
        private String target;

        @Schema(description = "저장된 채널 컨셉", example = "일상 브이로그와 맛집 탐방을 주제로 한 채널")
        private String concept;
    }
}
