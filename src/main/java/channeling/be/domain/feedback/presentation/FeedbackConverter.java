package channeling.be.domain.feedback.presentation;

import channeling.be.domain.feedback.domain.Feedback;
import channeling.be.domain.member.domain.Member;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.List;

public class FeedbackConverter {

    private static final ObjectMapper objectMapper = new ObjectMapper();

    public static Feedback toFeedback(Member member, String content, String contactInfo, List<String> imageUrls) {
        return Feedback.builder()
                .member(member)
                .content(content)
                .contactInfo(contactInfo)
                .imageUrls(toJson(imageUrls))
                .build();
    }

    public static FeedbackResDto.CreateFeedbackResDto toCreateFeedbackResDto(Feedback feedback) {
        return new FeedbackResDto.CreateFeedbackResDto(feedback.getId());
    }

    private static String toJson(List<String> imageUrls) {
        if (imageUrls == null || imageUrls.isEmpty()) return null;
        try {
            return objectMapper.writeValueAsString(imageUrls);
        } catch (JsonProcessingException e) {
            throw new RuntimeException("이미지 URL 직렬화 실패", e);
        }
    }
}
