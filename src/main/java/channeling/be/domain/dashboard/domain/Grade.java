package channeling.be.domain.dashboard.domain;

/**
 * 점수(0~100) → 등급 라벨 매핑.
 *
 * <pre>
 * 위험 0~39 / 주의 40~59 / 보통 60~74 / 우수 75~89 / 최상 90~100
 * </pre>
 */
public enum Grade {
    DANGER("위험", 0, 39),
    CAUTION("주의", 40, 59),
    NORMAL("보통", 60, 74),
    GOOD("우수", 75, 89),
    EXCELLENT("최상", 90, 100);

    private final String label;
    private final int min;
    private final int max;

    Grade(String label, int min, int max) {
        this.label = label;
        this.min = min;
        this.max = max;
    }

    public String getLabel() {
        return label;
    }

    /**
     * 점수에 해당하는 등급. score가 null이면 null 반환(데이터 부족/신규 채널).
     * 범위(0~100)를 벗어난 값은 양 끝 등급으로 클램프한다.
     */
    public static Grade from(Integer score) {
        if (score == null) {
            return null;
        }
        for (Grade grade : values()) {
            if (score >= grade.min && score <= grade.max) {
                return grade;
            }
        }
        return score < DANGER.min ? DANGER : EXCELLENT;
    }

    /** 등급 라벨. score가 null이면 null. */
    public static String labelOf(Integer score) {
        Grade grade = from(score);
        return grade == null ? null : grade.label;
    }
}
