package channeling.be.domain.dashboard.domain;

import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * 대시보드 LLM suggestion 카드.
 *
 * step=suggestions 수신 시 해당 dashboard 행의 기존 suggestion을 교체(전체 삭제 후 재삽입)한다.
 * 생성은 FastAPI(LLM), 저장은 Spring.
 */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ChannelSuggestion extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dashboard_id", nullable = false)
    private ChannelDashboard dashboard;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SuggestionType type;

    @Column(nullable = false, length = 100)
    private String title; // "역주행 영상 활용"

    @Column(nullable = false, length = 500)
    private String summary; // 카드에 보이는 짧은 분석 텍스트

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String projectedMetrics; // [{label:"조회수", value:"+42% 예상"}, ...]

    @Column(columnDefinition = "TEXT")
    private String detailAnalysis; // 상세 페이지 긴 분석

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String tips; // 상세 페이지 "채널 성장을 위한 팁" 리스트
}
