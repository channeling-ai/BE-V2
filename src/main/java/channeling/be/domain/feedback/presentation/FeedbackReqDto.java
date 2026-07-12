package channeling.be.domain.feedback.presentation;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

public class FeedbackReqDto {

    @Schema(name = "CreateFeedbackReqDto", description = "피드백 등록 요청 DTO (multipart/form-data)")
    public record CreateFeedbackReqDto(
            @NotBlank(message = "내용은 필수입니다.")
            @Size(max = 2000, message = "내용은 최대 2000자까지 입력할 수 있습니다.")
            @Schema(description = "문의사항/제안사항/문제점 내용", example = "앱 사용 중 리포트 로딩이 느립니다")
            String content,

            @Size(max = 100, message = "연락처 정보는 최대 100자까지 입력할 수 있습니다.")
            @Schema(description = "연락처 정보 (카카오톡, 인스타그램, 이메일 등)", example = "instagram: @user123")
            String contactInfo,

            @Schema(description = "첨부 이미지 (JPG, JPEG, PNG만 허용 / 최대 5개 / 총 최대 50MB)")
            List<MultipartFile> images
    ) {}
}
