package channeling.be.domain.dashboard.domain;

import java.util.List;

/**
 * 그래프 조회 기간. 기준일(최신 dashboardDate)로부터 "며칠 전" 지점들을 샘플링한다.
 *
 * <p>오프셋은 과거→현재(내림차순)로 선언하며, 지점 개수는 데이터 유무와 무관하게 고정이다.
 * <ul>
 *     <li>{@code WEEK} : 최근 7일, 약 2일 간격 4개 지점 (7, 5, 3, 0일 전)</li>
 *     <li>{@code MONTH}: 최근 28일, 7일(주간) 간격 5개 지점 (28, 21, 14, 7, 0일 전)</li>
 * </ul>
 */
public enum PeriodType {
    WEEK(List.of(7, 5, 3, 0)),
    MONTH(List.of(28, 21, 14, 7, 0));

    /** 기준일 기준 "며칠 전" 오프셋 (과거→현재 순). */
    private final List<Integer> dayOffsets;

    PeriodType(List<Integer> dayOffsets) {
        this.dayOffsets = dayOffsets;
    }

    public List<Integer> getDayOffsets() {
        return dayOffsets;
    }

    /** 가장 오래된 지점의 오프셋 (조회 구간 시작일 계산용). */
    public int getMaxOffset() {
        return dayOffsets.get(0);
    }
}
