package channeling.be.domain.onboarding.presentation;

import channeling.be.domain.channel.domain.Channel;

import static channeling.be.domain.onboarding.presentation.dto.OnboardingResDto.CompleteOnboardingResDto;

public class OnboardingConverter {

    public static CompleteOnboardingResDto toCompleteOnboardingResDto(Channel channel) {
        return CompleteOnboardingResDto.builder()
                .channelId(channel.getId())
                .target(channel.getTarget())
                .concept(channel.getConcept())
                .build();
    }
}
