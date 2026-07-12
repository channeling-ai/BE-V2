package channeling.be.domain.feedback.application;

import channeling.be.domain.feedback.presentation.FeedbackReqDto;
import channeling.be.domain.feedback.presentation.FeedbackResDto;
import channeling.be.domain.member.domain.Member;

public interface FeedbackService {
    FeedbackResDto.CreateFeedbackResDto createFeedback(FeedbackReqDto.CreateFeedbackReqDto dto, Member loginMember);
}
