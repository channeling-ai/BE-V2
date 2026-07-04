package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

// 추천 풀 DB 쓰기 전담(트랜잭션 경계). 외부 API 호출은 RecommendPoolService가 트랜잭션 밖에서 담당한다.
@Component
@RequiredArgsConstructor
public class RecommendPoolWriter {

    public static final long LEADER_THRESHOLD = 500_000L;

    private final ChannelPoolRepository channelPoolRepository;
    private final PoolVideoRepository poolVideoRepository;

    // 오늘 수집 결과가 있을 때만 기존 RIVAL 풀을 지우고 완전 교체한다(API 실패로 빈 결과가 오면 기존 데이터 유지).
    @Transactional
    public void upsertCategory(VideoCategory category, List<PopularVideoItem> items) {
        if (items.isEmpty()) return;
        poolVideoRepository.deleteByCategoryAndSource(category, RecommendSource.RIVAL);
        for (PopularVideoItem item : items) {
            if (item.videoId() == null || item.channelId() == null) continue;
            ChannelPool channel = upsertChannel(item, category);
            upsertVideo(item, channel, category);
        }
    }

    @Transactional
    public void applyStats(Map<String, Long> subscriberCounts) {
        for (ChannelPool channel : channelPoolRepository.findBySubscriberCountIsNull()) {
            Long sub = subscriberCounts.get(channel.getYoutubeChannelId());
            if (sub == null) continue;
            channel.updateStats(sub, sub >= LEADER_THRESHOLD);
        }
    }

    // 영상이 하나도 남지 않은 비리더 채널(고아)을 정리한다. RIVAL 영상 교체 직후 호출한다.
    @Transactional
    public int cleanupOrphanChannels() {
        return channelPoolRepository.deleteOrphanNonLeaders();
    }

    // 리더 채널의 최신 업로드 영상을 source=LEADER로 upsert. 채널은 이미 채널풀에 존재한다.
    @Transactional
    public void upsertLeaderVideos(ChannelPool channel, List<PopularVideoItem> items) {
        for (PopularVideoItem item : items) {
            if (item.videoId() == null) continue;
            poolVideoRepository.findByYoutubeVideoId(item.videoId())
                .ifPresentOrElse(
                    v -> v.updateSnapshot(item.title(), item.thumbnail(), item.viewCount(), item.publishedAt()),
                    () -> poolVideoRepository.save(PoolVideo.builder()
                        .youtubeVideoId(item.videoId())
                        .channelPool(channel)
                        .category(channel.getCategory())
                        .title(item.title())
                        .thumbnail(item.thumbnail())
                        .viewCount(item.viewCount())
                        .publishedAt(item.publishedAt())
                        .source(RecommendSource.LEADER)
                        .build())
                );
        }
    }

    private ChannelPool upsertChannel(PopularVideoItem item, VideoCategory category) {
        return channelPoolRepository.findByYoutubeChannelId(item.channelId())
            .orElseGet(() -> channelPoolRepository.save(ChannelPool.builder()
                .youtubeChannelId(item.channelId())
                .category(category)
                .channelTitle(item.channelTitle())
                .thumbnail(item.channelThumbnail())
                .isLeader(false)
                .build()));
    }

    private void upsertVideo(PopularVideoItem item, ChannelPool channel, VideoCategory category) {
        poolVideoRepository.findByYoutubeVideoId(item.videoId())
            .ifPresentOrElse(
                v -> v.updateSnapshot(item.title(), item.thumbnail(), item.viewCount(), item.publishedAt()),
                () -> poolVideoRepository.save(PoolVideo.builder()
                    .youtubeVideoId(item.videoId())
                    .channelPool(channel)
                    .category(category)
                    .title(item.title())
                    .thumbnail(item.thumbnail())
                    .viewCount(item.viewCount())
                    .publishedAt(item.publishedAt())
                    .source(RecommendSource.RIVAL)
                    .build())
            );
    }
}
