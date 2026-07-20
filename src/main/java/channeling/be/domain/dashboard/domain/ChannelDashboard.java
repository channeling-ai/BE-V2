package channeling.be.domain.dashboard.domain;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/**
 * 채널 일별 대시보드 행.
 *
 * (channel_id, dashboard_date) 자연키로 한 채널의 하루를 표현한다.
 * 점수 계산/수집은 FastAPI가 담당하고, 모든 DB 쓰기는 Spring이 한다.
 * step=scores 수신 시 오늘 행을 find-or-create 후 updateScores 한다 (raw_metrics 미저장).
 */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uk_channel_dashboard_channel_date",
        columnNames = {"channel_id", "dashboard_date"}))
public class ChannelDashboard extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id", nullable = false)
    private Channel channel;

    @Column(nullable = false)
    private LocalDate dashboardDate; // 이 행의 기준일 (KST)

    private Integer growthScore;     // 채널 성장
    private Integer growthDelta;
    private Integer algorithmScore;  // 알고리즘
    private Integer algorithmDelta;
    private Integer retentionScore;  // 시청 몰입
    private Integer retentionDelta;
    private Integer engagementScore; // 반응 밀도
    private Integer engagementDelta;
    private Integer inflowScore;     // 유입 활력
    private Integer inflowDelta;
    private Integer uploadScore;     // 업로드 성실도
    private Integer uploadDelta;

    private Integer subscriberDelta; // 한 달(28일) 구독자 순증감. 데이터 부족 → null

    @Column(columnDefinition = "text")
    private String situationSummary; // "현재 채널 상황 정리" 종합 문단. 생성 실패해도 null로 두고 카드는 그대로 발행 (SITUATION_SUMMARY_SPEC.md)

    /**
     * FastAPI가 윈도우 롤링 SUM으로 계산한 12개 점수를 저장.
     * 각 값은 nullable (YPP 미지원·데이터 부족·신규 채널이면 null).
     */
    public void updateScores(Integer growthScore, Integer growthDelta,
                             Integer algorithmScore, Integer algorithmDelta,
                             Integer retentionScore, Integer retentionDelta,
                             Integer engagementScore, Integer engagementDelta,
                             Integer inflowScore, Integer inflowDelta,
                             Integer uploadScore, Integer uploadDelta) {
        this.growthScore = growthScore;
        this.growthDelta = growthDelta;
        this.algorithmScore = algorithmScore;
        this.algorithmDelta = algorithmDelta;
        this.retentionScore = retentionScore;
        this.retentionDelta = retentionDelta;
        this.engagementScore = engagementScore;
        this.engagementDelta = engagementDelta;
        this.inflowScore = inflowScore;
        this.inflowDelta = inflowDelta;
        this.uploadScore = uploadScore;
        this.uploadDelta = uploadDelta;
    }

    /** 한 달(28일) 구독자 순증감 기록. 데이터 부족이면 null. */
    public void updateSubscriberDelta(Integer subscriberDelta) {
        this.subscriberDelta = subscriberDelta;
    }

    /** "현재 채널 상황 정리" 종합 문단 기록. 생성 실패했으면 null. */
    public void updateSituationSummary(String situationSummary) {
        this.situationSummary = situationSummary;
    }

    /**
     * {@link ScoreType}에 해당하는 점수 값 반환 (없으면 null).
     * 그래프 시계열처럼 타입으로 점수를 골라야 할 때 사용한다.
     */
    public Integer getScore(ScoreType type) {
        return switch (type) {
            case CHANNEL_GROWTH -> growthScore;
            case ALGORITHM -> algorithmScore;
            case VIEW_ENGAGEMENT -> retentionScore;
            case REACTION_DENSITY -> engagementScore;
            case INFLOW_ACTIVITY -> inflowScore;
            case UPLOAD_CYCLE -> uploadScore;
        };
    }
}
