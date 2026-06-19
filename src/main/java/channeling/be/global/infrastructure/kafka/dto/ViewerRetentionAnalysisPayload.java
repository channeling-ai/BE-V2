package channeling.be.global.infrastructure.kafka.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.List;

/**
 * 시청자 이탈 분석 결과.
 * YouTube Analytics API 데이터 + LLM 분석을 조합하여 생성된다.
 */
@Getter
@NoArgsConstructor
@ToString
public class ViewerRetentionAnalysisPayload {

    /** 이탈률이 가장 급격히 떨어지는 구간 */
    private CriticalSection criticalSection;

    /** 영상 전체의 시간대별 시청 유지율 그래프 (M:SS 형식, 0~100%) */
    private List<RetentionPoint> retentionGraph;

    /** LLM이 분석한 이탈 원인 목록 */
    private List<AnalysisItem> causes;

    /** LLM이 제안한 개선 방안 목록 */
    private List<AnalysisItem> improvements;

    /** 개선 방안 적용 시 기대 효과 */
    private String expectedEffect;

    /** 최대 이탈 구간 (analytics_service.build_critical_section 결과와 1:1 매핑) */
    @Getter
    @NoArgsConstructor
    @ToString
    public static class CriticalSection {
        /** 구간 시작 시간 (MM:SS, 예: "01:06") */
        private String startTime;
        /** 구간 종료 시간 (MM:SS, 예: "01:45") */
        private String endTime;
        /** 구간 길이 (초 단위 정수) */
        private int duration;
    }

    /** retention graph 눈금 1개 (analytics_service.build_retention_graph 결과 항목과 1:1 매핑) */
    @Getter
    @NoArgsConstructor
    @ToString
    public static class RetentionPoint {
        /** 시간 (M:SS 형식, 앞 0 없음, 예: "0:00", "1:30") */
        private String time;
        /** 시청 유지율 (0~100) */
        private int retentionRate;
    }

    /** causes / improvements 항목 1개 */
    @Getter
    @NoArgsConstructor
    @ToString
    public static class AnalysisItem {
        private String title;
        private String description;
    }
}
