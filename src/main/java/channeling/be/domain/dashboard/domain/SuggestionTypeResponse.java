package channeling.be.domain.dashboard.domain;

/**
 * 응답용 suggestion 타입. 저장/Kafka enum({@link SuggestionType})은 그대로 두고,
 * FE 스펙 이름으로만 노출하기 위한 매핑 전용 enum이다.
 *
 * <pre>
 * VIRAL_VIDEO        → VIDEO_REUSE
 * CONTENT_EFFICIENCY → CONTENT_EFFICIENCY
 * GENERAL_GROWTH     → GENERAL_GROWTH
 * TREND_KEYWORD      → TREND_KEYWORD
 * COMMENT_SENTIMENT  → COMMENT_ANALYSIS
 * </pre>
 */
public enum SuggestionTypeResponse {
    VIDEO_REUSE,
    CONTENT_EFFICIENCY,
    GENERAL_GROWTH,
    TREND_KEYWORD,
    COMMENT_ANALYSIS;

    public static SuggestionTypeResponse from(SuggestionType type) {
        return switch (type) {
            case VIRAL_VIDEO -> VIDEO_REUSE;
            case CONTENT_EFFICIENCY -> CONTENT_EFFICIENCY;
            case GENERAL_GROWTH -> GENERAL_GROWTH;
            case TREND_KEYWORD -> TREND_KEYWORD;
            case COMMENT_SENTIMENT -> COMMENT_ANALYSIS;
        };
    }
}
