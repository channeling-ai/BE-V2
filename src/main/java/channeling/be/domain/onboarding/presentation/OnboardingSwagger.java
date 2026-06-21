package channeling.be.domain.onboarding.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.onboarding.presentation.dto.OnboardingReqDto;
import channeling.be.domain.onboarding.presentation.dto.OnboardingResDto;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@Tag(name = "온보딩 API", description = "온보딩 관련 API입니다.")
public interface OnboardingSwagger {

    @Operation(summary = "온보딩 완료", description = "채널 타겟과 컨셉을 저장하고 온보딩을 완료합니다. 건너뛰기 시 빈 값(빈 문자열 또는 null)으로 요청합니다.")
    @PostMapping
    ApiResponse<OnboardingResDto.CompleteOnboardingResDto> completeOnboarding(
            @Parameter(hidden = true) @LoginMember Member member,
            @Valid @RequestBody OnboardingReqDto.CompleteOnboardingReqDto request);
}
