package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

/**
 * step=scores 의 result payload (camelCase).
 * scores 6종(각 score/delta nullable). 슬림화로 raw_metrics는 저장하지 않는다 —
 * FastAPI가 매번 YouTube에서 윈도우 전체를 페치해 점수만 계산·발행한다.
 *
 * graphPoints: 오늘(offset=0) 제외, 그래프 소급 포인트(GRAPH_MULTI_ANCHOR_BACKFILL_PLAN.md).
 * 같은 YouTube 수집 결과에서 앵커만 바꿔 계산한 값이라 추가 API 호출 없이 채워진다.
 * delta는 그래프 스펙에 없어 score만 담긴다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DashboardScoresPayload(
        Scores scores,
        Integer subscriberDelta, // 한 달(28일) 구독자 순증감. 데이터 부족 → null
        List<GraphPoint> graphPoints
) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Scores(
            ScoreItem growth,
            ScoreItem algorithm,
            ScoreItem retention,
            ScoreItem engagement,
            ScoreItem inflow,
            ScoreItem upload
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ScoreItem(
            Integer score, // nullable: YPP 미지원·데이터 부족·신규
            Integer delta
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GraphPoint(
            String date, // yyyy-MM-dd (KST) — 이 포인트가 나타내는 실제 달력 날짜
            GraphScores scores
    ) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record GraphScores(
            Integer growth,
            Integer algorithm,
            Integer retention,
            Integer engagement,
            Integer inflow,
            Integer upload
    ) {}
}
