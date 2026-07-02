package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.YoutubeApiKeyUtil;
import channeling.be.global.infrastructure.youtube.dto.model.ChannelStat;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendPoolCollector {

    public static final long LEADER_THRESHOLD = 500_000L;

    // KR mostPopular 발굴 대상 화이트리스트 (~14개)
    public static final List<VideoCategory> WHITELIST = List.of(
        VideoCategory.FILM_AND_ANIMATION, VideoCategory.AUTOS_AND_VEHICLES, VideoCategory.MUSIC,
        VideoCategory.PETS_AND_ANIMALS, VideoCategory.SPORTS, VideoCategory.TRAVEL_AND_EVENTS,
        VideoCategory.GAMING, VideoCategory.PEOPLE_AND_BLOGS, VideoCategory.COMEDY,
        VideoCategory.ENTERTAINMENT, VideoCategory.NEWS_AND_POLITICS, VideoCategory.HOWTO_AND_STYLE,
        VideoCategory.EDUCATION, VideoCategory.SCIENCE_AND_TECHNOLOGY
    );

    private final YoutubeApiKeyUtil youtube;
    private final ChannelPoolRepository channelPoolRepository;
    private final PoolVideoRepository poolVideoRepository;

    @Transactional
    public void discover() {
        for (VideoCategory category : WHITELIST) {
            List<PopularVideoItem> items = youtube.getMostPopularByCategory(category.getId());
            for (PopularVideoItem item : items) {
                if (item.videoId() == null || item.channelId() == null) continue;
                ChannelPool channel = upsertChannel(item, category);
                upsertVideo(item, channel, category);
            }
            log.info("[추천배치] 발굴 완료 - category={}, 수집 {}건", category, items.size());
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

    @Transactional
    public void classify() {
        List<ChannelPool> pending = channelPoolRepository.findBySubscriberCountIsNull();
        if (pending.isEmpty()) return;
        List<String> ids = pending.stream().map(ChannelPool::getYoutubeChannelId).toList();
        Map<String, Long> subs = youtube.getChannelStats(ids).stream()
            .filter(s -> s.subscriberCount() != null)
            .collect(Collectors.toMap(ChannelStat::channelId, ChannelStat::subscriberCount));
        for (ChannelPool channel : pending) {
            Long sub = subs.get(channel.getYoutubeChannelId());
            if (sub == null) continue;
            channel.updateStats(sub, sub >= LEADER_THRESHOLD);
        }
        log.info("[추천배치] 체급분류 완료 - 대상 {}건", pending.size());
    }
}
