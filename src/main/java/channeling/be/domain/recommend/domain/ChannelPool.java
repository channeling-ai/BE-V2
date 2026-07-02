package channeling.be.domain.recommend.domain;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.video.domain.VideoCategory;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class ChannelPool extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String youtubeChannelId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private VideoCategory category;

    private Long subscriberCount;

    @Column(nullable = false)
    private boolean isLeader;

    private String channelTitle;
    private String thumbnail;

    public void updateStats(Long subscriberCount, boolean isLeader) {
        this.subscriberCount = subscriberCount;
        this.isLeader = isLeader;
    }
}
