package channeling.be.domain.video.domain;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Video extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "channel_id", nullable = false)
    private Channel channel;

    @Column(nullable = false, unique = true)
    private String youtubeVideoId; // 영상 ID (유튜브 영상 ID)

    @Enumerated(EnumType.STRING)
    @Column
    private VideoCategory videoCategory; // long, short 여부

    @Column
    private String title; // 영상 제목

    @Column
    private Long view; // 영상 조회수

    @Column
    private Long likeCount; // 영상 좋아요 수

    @Column
    private Long commentCount; // 영상 댓글 수

    @Column
    private String link; // 영상 링크

    @Column
    private LocalDateTime uploadDate; // 업로드 날짜

    @Column
    private String thumbnail; // 썸네일 사진

    @Column(length = 5000)
    private String description; // 영상 설명

    // 롱폼/숏폼 구분: SHORTS 카테고리가 아니면 모두 롱폼으로 간주 (채널 영상/리포트 목록 필터와 동일 규칙)
    public VideoType getVideoType() {
        return VideoCategory.SHORTS.equals(videoCategory) ? VideoType.SHORTS : VideoType.LONG;
    }
}
