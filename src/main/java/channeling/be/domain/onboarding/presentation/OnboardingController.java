package channeling.be.domain.onboarding.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.onboarding.application.OnboardingService;
import channeling.be.domain.onboarding.presentation.dto.OnboardingReqDto;
import channeling.be.domain.onboarding.presentation.dto.OnboardingResDto;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static channeling.be.domain.onboarding.presentation.OnboardingConverter.toCompleteOnboardingResDto;

@RequiredArgsConstructor
@RestController
@RequestMapping("/onboarding")
@Tag(name = "온보딩 API", description = "온보딩 관련 API입니다.")
public class OnboardingController implements OnboardingSwagger {

    private final OnboardingService onboardingService;

    @Override
    @PostMapping
    public ApiResponse<OnboardingResDto.CompleteOnboardingResDto> completeOnboarding(
            @LoginMember Member member,
            @Valid @RequestBody OnboardingReqDto.CompleteOnboardingReqDto request) {
        return ApiResponse.onSuccess(
                toCompleteOnboardingResDto(onboardingService.completeOnboarding(member, request)));
    }
}
