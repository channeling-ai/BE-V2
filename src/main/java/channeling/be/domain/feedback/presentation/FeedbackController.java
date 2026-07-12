package channeling.be.domain.feedback.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.feedback.application.FeedbackService;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/feedbacks")
public class FeedbackController implements FeedbackSwagger {

    private final FeedbackService feedbackService;

    @Override
    @PostMapping(value = "", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<FeedbackResDto.CreateFeedbackResDto> createFeedback(
            @Valid @ModelAttribute FeedbackReqDto.CreateFeedbackReqDto dto,
            @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(feedbackService.createFeedback(dto, loginMember));
    }
}
