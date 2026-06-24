package channeling.be.domain.channel.presentation.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

public class ChannelRequestDto {
    @Getter
    public static class EditChannelConceptReqDto{
        @NotBlank(message = "채널 컨셉은 필수 입력값입니다.") // null/빈문자열/공백 방지
        @Size(max = 150, message = "채널 컨셉은 최대 150자까지 입력할 수 있습니다.")
        @Schema(type = "string", description = "수정할 채널의 컨셉입니다", example = "기술 리뷰")
        String concept; // 수정할 컨셉 정보
    }

    @Getter
    public static class EditChannelTargetReqDto{
        @NotBlank(message = "채널 타겟은 필수 입력값입니다.") // null/빈문자열/공백 방지
        @Size(max = 50, message = "채널 타겟은 최대 50자까지 입력할 수 있습니다.")
        @Schema(type = "string", description = "수정할 채널의 타겟입니다", example = "20대 대학생")
        String target; // 수정할 타겟 정보
    }
}
