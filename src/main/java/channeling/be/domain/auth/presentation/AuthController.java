package channeling.be.domain.auth.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.auth.application.AuthService;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@Slf4j
@RequestMapping("/auth")
public class AuthController implements AuthSwagger {

    private final AuthService authService;

    @Override
    @PostMapping("/logout")
    public ApiResponse<Void> logout(
            @LoginMember Member member,
            @RequestHeader("Authorization") String accessToken) {
        authService.logout(member, accessToken);
        return ApiResponse.onSuccess(null);
    }
}
