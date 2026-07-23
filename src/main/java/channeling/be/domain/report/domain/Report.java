package channeling.be.domain.report.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.video.domain.Video;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(uniqueConstraints = @UniqueConstraint(
        name = "uq_report_video_start_end",
        columnNames = {"video_id", "start_date", "end_date"}))
@Getter
@Builder
@AllArgsConstructor
public class Report extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "video_id", nullable = false)
    private Video video;

    @Column
    private String title;

    @Column
    private Long view;

    @Column
    private Double viewChannelAvg;

    @Column
    private Long likeCount;

    @Column
    private Double likeChannelAvg;

    @Column
    private Long comment;

    @Column
    private Double commentChannelAvg;

    @Column
    private Integer concept;

    @Column
    private Integer seo;

    @Column
    private Integer revisit;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String summary;

    @Column
    private Long totalCommentCount;

    @Column
    private Long neutralComment;

    @Column
    private Long adviceComment;

    @Column
    private Long positiveComment;

    @Column
    private Long negativeComment;

    @Column
    private Double positiveCommentPercent;

    @Column
    private Double negativeCommentPercent;

    @Column
    private Double neutralCommentPercent;

    @Column
    private Double adviceCommentPercent;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String commentSummary;

    @Column(columnDefinition = "TEXT")
    private String leaveAnalyze;

    @Column(columnDefinition = "TEXT")
    private String optimization;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String overviewSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String analysisSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String seoSummary;

    @Column
    private LocalDate startDate;

    @Column
    private LocalDate endDate;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private String retentionGraph; // 시청 유지율 그래프 (10포인트 JSON 배열)

    public void updateOverview(String summary,
                               Long view, Double viewChannelAvg,
                               Long likeCount, Double likeChannelAvg,
                               Long commentCount, Double commentChannelAvg,
                               Integer concept, Integer seo, Integer revisit,
                               Long totalCommentCount,
                               Long positiveComment, Long negativeComment,
                               Long neutralComment, Long adviceComment,
                               Double positiveCommentPercent, Double negativeCommentPercent,
                               Double neutralCommentPercent, Double adviceCommentPercent,
                               String commentSummary, String overviewSummary,
                               String seoSummary) {
        this.summary = summary;
        this.view = view;
        this.viewChannelAvg = viewChannelAvg;
        this.likeCount = likeCount;
        this.likeChannelAvg = likeChannelAvg;
        this.comment = commentCount;
        this.commentChannelAvg = commentChannelAvg;
        this.concept = concept;
        this.seo = seo;
        this.revisit = revisit;
        this.totalCommentCount = totalCommentCount;
        this.positiveComment = positiveComment;
        this.negativeComment = negativeComment;
        this.neutralComment = neutralComment;
        this.adviceComment = adviceComment;
        this.positiveCommentPercent = positiveCommentPercent;
        this.negativeCommentPercent = negativeCommentPercent;
        this.neutralCommentPercent = neutralCommentPercent;
        this.adviceCommentPercent = adviceCommentPercent;
        if (commentSummary != null) this.commentSummary = commentSummary;
        if (overviewSummary != null) this.overviewSummary = overviewSummary;
        if (seoSummary != null) this.seoSummary = seoSummary;
    }

    public void updateAnalysis(String leaveAnalyze, String optimization, String retentionGraph, String analysisSummary) {
        this.leaveAnalyze = leaveAnalyze;
        this.optimization = optimization;
        this.retentionGraph = retentionGraph;
        if (analysisSummary != null) this.analysisSummary = analysisSummary;
    }
}
