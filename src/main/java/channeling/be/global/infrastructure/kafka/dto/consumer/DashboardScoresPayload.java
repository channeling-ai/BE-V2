package channeling.be.global.infrastructure.kafka.dto.consumer;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * step=scores 의 result payload (camelCase).
 * scores 6종(각 score/delta nullable). 슬림화로 raw_metrics는 저장하지 않는다 —
 * FastAPI가 매번 YouTube에서 윈도우 전체를 페치해 점수만 계산·발행한다.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DashboardScoresPayload(
        Scores scores,
        Integer subscriberDelta // 한 달(28일) 구독자 순증감. 데이터 부족 → null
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
}
