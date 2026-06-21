package channeling.be.domain.onboarding.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.onboarding.presentation.dto.OnboardingReqDto;

public interface OnboardingService {

    /**
     * 온보딩 완료 처리. 로그인 멤버의 채널에 타겟/컨셉을 저장한다.
     *
     * @param member  로그인 멤버
     * @param request 채널 타겟/컨셉 (건너뛰기 시 빈 값)
     * @return 갱신된 채널
     */
    Channel completeOnboarding(Member member, OnboardingReqDto.CompleteOnboardingReqDto request);
}
