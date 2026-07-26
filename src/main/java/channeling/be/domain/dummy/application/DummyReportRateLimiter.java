package channeling.be.domain.dummy.application;

/**
 * 체험 API의 IP 단위 요청 제한.
 * 캐시 히트든 생성이든 모든 요청을 세서 읽기 폭주까지 막는다 (섹션 API라 정상 사용자도 영상 1개당 최대 4회 호출한다).
 */
public interface DummyReportRateLimiter {

    /**
     * 요청 1건을 기록하고 한도 내인지 판단한다.
     *
     * @return 한도 내면 true, 시간/일 한도 중 하나라도 초과하면 false
     */
    boolean tryConsume(String clientIp);
}
