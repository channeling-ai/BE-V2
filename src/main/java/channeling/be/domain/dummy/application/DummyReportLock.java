package channeling.be.domain.dummy.application;

import java.util.Optional;

/**
 * 같은 영상에 대한 더미 리포트 중복 생성을 막는 배타 락.
 * 프론트가 섹션 4개를 동시에 호출하면 캐시가 채워지기 전이라 모두 미스가 되므로,
 * 생성 직전에 videoId 단위로 한 건만 통과시킨다.
 * 인터페이스로 두는 이유는 서비스의 동시성 동작을 Redis 없이 단위 테스트하기 위함이다.
 */
public interface DummyReportLock {

    /**
     * @return 획득 성공 시 해제에 쓸 토큰, 이미 다른 요청이 생성 중이면 empty
     */
    Optional<String> acquire(String youtubeVideoId);

    /**
     * 내가 잡은 락일 때만 해제한다. 토큰이 다르면(TTL 만료 후 남이 재획득) 아무것도 하지 않는다.
     */
    void release(String youtubeVideoId, String token);
}
