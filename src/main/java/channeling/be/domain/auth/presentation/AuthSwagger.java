package channeling.be.domain.auth.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;

@Tag(name = "인증 API", description = "인증 관련 API입니다.")
public interface AuthSwagger {

    @Operation(
            summary = "로그아웃 API",
            description = "로그아웃을 처리합니다. Authorization 헤더의 액세스 토큰을 블랙리스트에 추가하고, "
                    + "저장된 구글 액세스 토큰을 삭제합니다. 이후 동일 토큰으로의 요청은 필터에서 거절됩니다."
    )
    @PostMapping("/logout")
    ApiResponse<Void> logout(
            @Parameter(hidden = true) @LoginMember Member member,
            @Parameter(hidden = true) String accessToken);
}
