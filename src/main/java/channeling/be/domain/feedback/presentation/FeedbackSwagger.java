package channeling.be.domain.feedback.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;

@Tag(name = "피드백 API", description = "피드백(문의사항, 제안사항, 문제점) 관련 API입니다.")
public interface FeedbackSwagger {

    @Operation(summary = "피드백 등록", description = """
            사용자가 피드백(문의사항, 제안사항, 문제점)을 등록합니다.
            첨부 파일을 포함할 수 있으며 multipart/form-data로 전송합니다.
            - content: 필수, 최대 2000자
            - contactInfo: 선택, 최대 100자
            - images: 선택, JPG/JPEG/PNG만 허용, 최대 5개, 총 최대 50MB
            """)
    @PostMapping(value = "", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiResponse<FeedbackResDto.CreateFeedbackResDto> createFeedback(
            @Parameter(description = "피드백 등록 요청 (multipart/form-data)")
            FeedbackReqDto.CreateFeedbackReqDto dto,
            @Parameter(hidden = true)
            @LoginMember Member loginMember);
}
