package channeling.be.domain.report.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.video.domain.Video;
import jakarta.persistence.*;
import lombok.*;

@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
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

    @Column(columnDefinition = "TEXT")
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
    private Integer positivePct;

    @Column
    private Integer negativePct;

    @Column
    private Integer neutralPct;

    @Column
    private Integer advicePct;

    @Column(columnDefinition = "TEXT")
    private String commentAnalysis;

    @Column(columnDefinition = "TEXT")
    private String leaveAnalyze;

    @Column(columnDefinition = "TEXT")
    private String optimization;

    @Column(columnDefinition = "TEXT")
    private String overviewSummary;

    @Column(columnDefinition = "TEXT")
    private String retentionSummary;

    @Column(columnDefinition = "TEXT")
    private String seoSummary;

    public void updateOverview(String summary,
                               Long view, Double viewChannelAvg,
                               Long likeCount, Double likeChannelAvg,
                               Long commentCount, Double commentChannelAvg,
                               Integer concept, Integer seo, Integer revisit,
                               Long totalCommentCount,
                               Long positiveComment, Long negativeComment,
                               Long neutralComment, Long adviceComment,
                               Integer positivePct, Integer negativePct,
                               Integer neutralPct, Integer advicePct,
                               String commentAnalysis, String overviewSummary) {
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
        this.positivePct = positivePct;
        this.negativePct = negativePct;
        this.neutralPct = neutralPct;
        this.advicePct = advicePct;
        this.commentAnalysis = commentAnalysis;
        this.overviewSummary = overviewSummary;
    }

    public void updateAnalysis(String leaveAnalyze, String optimization,
                               String retentionSummary, String seoSummary) {
        this.leaveAnalyze = leaveAnalyze;
        this.optimization = optimization;
        this.retentionSummary = retentionSummary;
        this.seoSummary = seoSummary;
    }
}
