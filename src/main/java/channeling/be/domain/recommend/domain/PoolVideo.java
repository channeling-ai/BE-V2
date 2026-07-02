package channeling.be.domain.recommend.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.video.domain.VideoCategory;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class PoolVideo extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String youtubeVideoId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_pool_id", nullable = false)
    private ChannelPool channelPool;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VideoCategory category;

    private String title;
    private String thumbnail;
    private Long viewCount;
    private LocalDateTime publishedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private RecommendSource source;

    public void updateSnapshot(String title, String thumbnail, Long viewCount, LocalDateTime publishedAt) {
        this.title = title;
        this.thumbnail = thumbnail;
        this.viewCount = viewCount;
        this.publishedAt = publishedAt;
    }
}
