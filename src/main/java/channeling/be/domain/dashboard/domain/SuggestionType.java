package channeling.be.domain.dashboard.domain;

public enum SuggestionType {
    VIRAL_VIDEO,        // 역주행 영상 활용
    CONTENT_EFFICIENCY, // 콘텐츠 효율 진단 (카테고리별 조회수/구독전환 불균형)
    GENERAL_GROWTH,     // 일반 성장 분석 (위 둘 다 없을 때의 최종 안전망)
    TREND_KEYWORD,      // 트렌드 키워드 공략
    COMMENT_SENTIMENT   // 댓글 여론 분석
}
