package channeling.be.domain.comment.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.report.domain.Report;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Comment extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "report_id", nullable = false)
    private Report report;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    CommentType commentType;

    @Column(nullable = false, columnDefinition = "TEXT")
    String content;

    @Column
    private String author;

    @Column(name = "author_profile_image_url", length = 500)
    private String authorProfileImageUrl;

    @Column
    private Long likeCount;

    @Column(name = "published_at")
    private LocalDateTime publishedAt;

    @Column(name = "is_representative", nullable = false)
    @Builder.Default
    private boolean representative = false;
}
