package channeling.be.domain.channel.domain;

import channeling.be.domain.TrendKeyword.domain.TrendKeyword;
import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.idea.domain.Idea;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.video.domain.VideoCategory;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.BatchSize;

import java.time.LocalDateTime;
import java.util.List;

@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Channel extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "member_id", nullable = false, unique = true)
    private Member member;

    // TODO : 허유진, 사용 확인 필요
    @OneToMany(mappedBy = "channel", fetch = FetchType.LAZY)
    @BatchSize(size = 10)
    private List<Idea> ideas;

    @Column(nullable = false, unique = true)
    private String youtubeChannelId; // 채널 ID (유튜브 채널 ID)

    @Column(nullable = false, unique = true)
    private String youtubePlaylistId; // 플레이리스트 ID (유튜브 플레이리스트 ID)

    @Column(nullable = false)
    private String name; // 채널 이름

    @Column(nullable = false)
    private Long view; // 조회수

    @Column(nullable = false)
    private Long likeCount; // 좋아요 수

    @Column(nullable = false)
    private Long subscribe; // 구독자 수

    @Column(nullable = false)
    private Long share; // 공유 수

    @Column(nullable = false)
    private Long videoCount; // 영상 수

    @Column(nullable = false)
    private Long comment; // 체널 총 댓글 수

    @Column(nullable = false)
    private String link; // 채널 링크

    @Column(nullable = false)
    private LocalDateTime joinDate; // 채널 가입일

    @Column(nullable = false)
    private String target; // 시청자 타겟

    @Column(nullable = false)
    private String concept; // 채널 컨셉

    @Column(nullable = false)
    private String image; // 채널 프로필 이미지

    @Enumerated(EnumType.STRING)
    private VideoCategory channelHashTag; // 채널 해시태그

    @Column(nullable = false)
    private LocalDateTime channelUpdateAt; // 채널 정보 업데이트 시기

    @OneToMany(mappedBy = "channel", fetch = FetchType.LAZY)
    @BatchSize(size = 20)
    private List<TrendKeyword> trends;

    public void editConcept(String concept) {
        this.concept = concept;
    }
    public void editTarget(String target) {
        this.target = target;
    }

    // 온보딩 완료: 타겟/컨셉 저장 (건너뛰기 시 null → 빈 문자열, nullable=false 보장)
    public void completeOnboarding(String target, String concept) {
        this.target = target == null ? "" : target;
        this.concept = concept == null ? "" : concept;
    }

    public void updateChannelStats(Long totalLikeCount, Long totalCommentCount) {
        this.likeCount = totalLikeCount;
        this.comment = totalCommentCount;
        this.channelUpdateAt = LocalDateTime.now();
    }

    public void updateChannelInfo(String title, String channelId, String uploadPlaylistId, String profileImageUrl, String channelUrl, LocalDateTime publishedAt, Long viewCount, Long subscriberCount, Long videoCount,
        long likeCount, long commentCount,String topCategoryId,long shares) {
        this.name = title;
        this.youtubeChannelId = channelId;
        this.youtubePlaylistId = uploadPlaylistId;
        this.image = profileImageUrl;
        this.link = channelUrl;
        this.joinDate = publishedAt;
        this.view = viewCount;
        this.subscribe = subscriberCount;
        this.videoCount = videoCount;
        this.likeCount = likeCount;
        this.comment = commentCount;
        this.channelUpdateAt = LocalDateTime.now();
        this.channelHashTag = VideoCategory.ofId(topCategoryId);
        this.share=shares;
    }
}
