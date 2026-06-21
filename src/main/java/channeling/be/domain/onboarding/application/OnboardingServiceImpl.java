package channeling.be.domain.onboarding.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.onboarding.presentation.dto.OnboardingReqDto;
import channeling.be.response.exception.handler.ChannelHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import static channeling.be.response.code.status.ErrorStatus._CHANNEL_NOT_FOUND;

@RequiredArgsConstructor
@Transactional(readOnly = true)
@Slf4j
@Service
public class OnboardingServiceImpl implements OnboardingService {

    private final ChannelRepository channelRepository;

    @Override
    @Transactional
    public Channel completeOnboarding(Member member, OnboardingReqDto.CompleteOnboardingReqDto request) {
        Channel channel = channelRepository.findByMember(member)
                .orElseThrow(() -> new ChannelHandler(_CHANNEL_NOT_FOUND));

        channel.completeOnboarding(request.getTarget(), request.getConcept()); // 더티체킹
        return channel;
    }
}
