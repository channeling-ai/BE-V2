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
import java.util.stream.Collectors;

// 추천 풀 DB 쓰기 전담(트랜잭션 경계). 외부 API 호출은 RecommendPoolCollector가 트랜잭션 밖에서 담당한다.
@Component
@RequiredArgsConstructor
public class RecommendPoolWriter {

    public static final long LEADER_THRESHOLD = 500_000L;

    private final ChannelPoolRepository channelPoolRepository;
    private final PoolVideoRepository poolVideoRepository;

    // 오늘 수집 결과가 있을 때만 기존 RIVAL 풀을 갱신한다(API 실패로 빈 결과가 오면 기존 데이터 유지).
    // 존재하는 영상은 upsert로 PK를 유지하고, 이번 수집에서 빠진 영상만 삭제해 recommend_report의 FK 연결을 보존한다.
    // 기존 채널/영상은 루프 전에 한 번에 조회해 아이템당 개별 SELECT(N+1)를 피한다.
    @Transactional
    public void upsertCategory(VideoCategory category, List<PopularVideoItem> items) {
        List<PopularVideoItem> valid = items.stream()
            .filter(item -> item.videoId() != null && item.channelId() != null)
            .toList();
        if (valid.isEmpty()) return;

        List<String> videoIds = valid.stream().map(PopularVideoItem::videoId).toList();
        poolVideoRepository.deleteByCategoryAndSourceAndYoutubeVideoIdNotIn(
            category, RecommendSource.RIVAL, videoIds);

        Map<String, ChannelPool> channelsById = channelPoolRepository
            .findByYoutubeChannelIdIn(valid.stream().map(PopularVideoItem::channelId).distinct().toList())
            .stream().collect(Collectors.toMap(ChannelPool::getYoutubeChannelId, c -> c));
        Map<String, PoolVideo> videosById = poolVideoRepository.findByYoutubeVideoIdIn(videoIds)
            .stream().collect(Collectors.toMap(PoolVideo::getYoutubeVideoId, v -> v));

        for (PopularVideoItem item : valid) {
            ChannelPool channel = channelsById.get(item.channelId());
            if (channel == null) {
                channel = channelPoolRepository.save(newChannel(item, category));
                channelsById.put(item.channelId(), channel);
            }
            PoolVideo existing = videosById.get(item.videoId());
            if (existing != null) {
                existing.updateSnapshot(item.title(), item.thumbnail(), item.viewCount(), item.publishedAt());
            } else {
                poolVideoRepository.save(newVideo(item, channel, category, RecommendSource.RIVAL));
            }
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
    // 기존 영상은 루프 전에 한 번에 조회해 아이템당 개별 SELECT(N+1)를 피한다.
    @Transactional
    public void upsertLeaderVideos(ChannelPool channel, List<PopularVideoItem> items) {
        List<PopularVideoItem> valid = items.stream()
            .filter(item -> item.videoId() != null)
            .toList();
        if (valid.isEmpty()) return;

        Map<String, PoolVideo> videosById = poolVideoRepository
            .findByYoutubeVideoIdIn(valid.stream().map(PopularVideoItem::videoId).toList())
            .stream().collect(Collectors.toMap(PoolVideo::getYoutubeVideoId, v -> v));

        for (PopularVideoItem item : valid) {
            PoolVideo existing = videosById.get(item.videoId());
            if (existing != null) {
                existing.updateSnapshot(item.title(), item.thumbnail(), item.viewCount(), item.publishedAt());
            } else {
                poolVideoRepository.save(newVideo(item, channel, channel.getCategory(), RecommendSource.LEADER));
            }
        }
    }

    private ChannelPool newChannel(PopularVideoItem item, VideoCategory category) {
        return ChannelPool.builder()
            .youtubeChannelId(item.channelId())
            .category(category)
            .channelTitle(item.channelTitle())
            .thumbnail(item.channelThumbnail())
            .isLeader(false)
            .build();
    }

    private PoolVideo newVideo(PopularVideoItem item, ChannelPool channel, VideoCategory category, RecommendSource source) {
        return PoolVideo.builder()
            .youtubeVideoId(item.videoId())
            .channelPool(channel)
            .category(category)
            .title(item.title())
            .thumbnail(item.thumbnail())
            .viewCount(item.viewCount())
            .publishedAt(item.publishedAt())
            .source(source)
            .build();
    }
}
