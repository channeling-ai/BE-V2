package channeling.be.domain.auth.application;

import channeling.be.domain.member.domain.Member;
import channeling.be.global.infrastructure.redis.RedisUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@RequiredArgsConstructor
@Service
public class AuthServiceImpl implements AuthService {

    private final RedisUtil redisUtil;

    @Override
    public void logout(Member loginMember, String accessToken) {
        // Google Access Token 삭제
        redisUtil.deleteGoogleAccessToken(loginMember.getId());

        // 레디스 블랙리스트에 토큰 추가 (동일 토큰 재사용 방지, 필터에서 거절)
        String subAccessToken = accessToken.replaceFirst("(?i)Bearer ", "");
        redisUtil.addAccessTokenToBlackList(subAccessToken);

        log.info("로그아웃 처리 완료: memberId={}, googleId={}", loginMember.getId(), loginMember.getGoogleId());
    }
}
