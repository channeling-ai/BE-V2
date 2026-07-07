package channeling.be.domain.dashboard.domain;

/**
 * 대시보드 채널 점수 6종. (응답 노출 순서 = 선언 순서)
 * 각 타입은 {@link ChannelDashboard}의 score/delta 컬럼 한 쌍에 매핑된다.
 */
public enum ScoreType {
    CHANNEL_GROWTH,   // 채널 성장  (growthScore / growthDelta)
    ALGORITHM,        // 알고리즘    (algorithmScore / algorithmDelta)
    VIEW_ENGAGEMENT,  // 시청 몰입  (retentionScore / retentionDelta)
    REACTION_DENSITY, // 반응 밀도  (engagementScore / engagementDelta)
    INFLOW_ACTIVITY,  // 유입 활력  (inflowScore / inflowDelta)
    UPLOAD_CYCLE      // 업로드 주기 (uploadScore / uploadDelta)
}
