package channeling.be.domain.onboarding.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;
import lombok.Getter;

public class OnboardingReqDto {

    @Getter
    public static class CompleteOnboardingReqDto {
        // 건너뛰기 가능: 빈 문자열 또는 null 허용 (@Size 는 null 을 통과시킴)
        @Size(max = 50, message = "채널 타겟은 최대 50자까지 입력할 수 있습니다.")
        @Schema(type = "string", description = "채널 타겟 (건너뛰기 시 빈 문자열 또는 null)", example = "20대 직장인 브이로거")
        private String target;

        @Size(max = 150, message = "채널 컨셉은 최대 150자까지 입력할 수 있습니다.")
        @Schema(type = "string", description = "채널 컨셉 (건너뛰기 시 빈 문자열 또는 null)", example = "일상 브이로그와 맛집 탐방을 주제로 한 채널")
        private String concept;
    }
}
