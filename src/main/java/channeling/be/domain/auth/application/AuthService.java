package channeling.be.domain.auth.application;

import channeling.be.domain.member.domain.Member;

public interface AuthService {

    /**
     * 로그아웃 처리.
     * - Authorization 헤더의 액세스 토큰을 Redis 블랙리스트에 추가
     * - Redis에 저장된 구글 액세스 토큰 삭제
     *
     * @param loginMember 로그인한 멤버
     * @param accessToken Authorization 헤더 값 (Bearer 포함)
     */
    void logout(Member loginMember, String accessToken);
}
