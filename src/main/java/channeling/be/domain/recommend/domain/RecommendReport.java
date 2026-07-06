package channeling.be.domain.recommend.domain;

import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class RecommendReport extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // 캐시 키 — 유저 무관, 영상당 1행
    @Column(nullable = false, unique = true)
    private String youtubeVideoId;

    // 표시 편의. 풀 갱신으로 영상이 빠져도 리포트는 유지되므로 nullable
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "pool_video_id")
    private PoolVideo poolVideo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecommendReportStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String summaryJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String commentJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String metricsJson;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String optimizationJson;

    private LocalDateTime generatedAt;

    public void complete(String summaryJson, String commentJson, String metricsJson, String optimizationJson) {
        this.summaryJson = summaryJson;
        this.commentJson = commentJson;
        this.metricsJson = metricsJson;
        this.optimizationJson = optimizationJson;
        this.status = RecommendReportStatus.COMPLETED;
        this.generatedAt = LocalDateTime.now();
    }

    public void fail() {
        this.status = RecommendReportStatus.FAILED;
    }

    public void reopen(PoolVideo poolVideo) {
        this.poolVideo = poolVideo;
        this.status = RecommendReportStatus.PENDING;
    }
}
