package channeling.be.global.infrastructure.kafka.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

import java.util.List;

/**
 * 알고리즘 최적화 분석 결과.
 * YouTube 영상 메타데이터(제목/설명/해시태그 등)를 LLM이 분석하여 카테고리별 점수와 개선안을 반환한다.
 */
@Getter
@NoArgsConstructor
@ToString
public class AlgorithmOptimizationPayload {

    /** 카테고리별 분석 결과 (TITLE, DESCRIPTION, HASHTAG 등) */
    private List<CategoryAnalysis> categoryList;

    /** LLM이 추가로 제안하는 최적화 항목 */
    private List<String> additionalSuggestions;

    /** 카테고리 1개의 분석 결과 */
    @Getter
    @NoArgsConstructor
    @ToString
    public static class CategoryAnalysis {
        /** 카테고리 식별자 (예: "TITLE", "DESCRIPTION", "HASHTAG") */
        private String category;
        /** LLM 평가 점수 (0~10) */
        private int score;
        /** 점수 구간별 등급 — Python에서 주입 (NEEDS_IMPROVEMENT: 0~3 / NORMAL: 4~6 / GOOD: 7~10) */
        private String grade;
        private List<Issue> issues;
    }

    /** 카테고리 내 개별 이슈 항목 */
    @Getter
    @NoArgsConstructor
    @ToString
    public static class Issue {
        /** 이슈 유형 (PROBLEM / IMPROVEMENT / CURRENT_STATUS) */
        private String type;
        /** 이슈 설명 (null 가능) */
        private String content;
        /** 구체적인 예시 텍스트 (null 가능) */
        private String examples;
    }
}
