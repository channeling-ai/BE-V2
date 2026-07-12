package channeling.be.domain.feedback.presentation;

import channeling.be.domain.feedback.domain.Feedback;
import channeling.be.domain.member.domain.Member;

import java.util.List;

public class FeedbackConverter {

    public static Feedback toFeedback(Member member, String content, String contactInfo, List<String> imageUrls) {
        return Feedback.builder()
                .member(member)
                .content(content)
                .contactInfo(contactInfo)
                .imageUrls(imageUrls == null || imageUrls.isEmpty() ? null : imageUrls)
                .build();
    }

    public static FeedbackResDto.CreateFeedbackResDto toCreateFeedbackResDto(Feedback feedback) {
        return new FeedbackResDto.CreateFeedbackResDto(feedback.getId());
    }
}
