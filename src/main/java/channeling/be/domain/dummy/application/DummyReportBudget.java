package channeling.be.domain.dummy.application;

/**
 * 체험 리포트 생성의 글로벌 일일 비용 상한.
 * 익명 공개 API라 사용량 상한이 곧 지출 상한이다.
 */
public interface DummyReportBudget {

    /**
     * 오늘 누적 비용이 상한을 넘었는지. 생성 직전(추천/캐시 히트 이후)에만 확인한다 —
     * 예산이 소진돼도 비용 0인 히트 경로는 계속 응답한다.
     */
    boolean isExhausted();

    /** 성공한 생성의 실제 비용만 누적한다. */
    void add(double usd);
}
