package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.YoutubeApiKeyUtil;
import channeling.be.global.infrastructure.youtube.dto.model.ChannelStat;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// 추천 풀 수집 오케스트레이터: YouTube 외부 API 호출 → RecommendPoolWriter에 DB 반영 위임(트랜잭션 밖).
@Slf4j
@Service
@RequiredArgsConstructor
public class RecommendPoolSyncService {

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
    private final RecommendPoolWriter writer;

    public void discover() {
        for (VideoCategory category : WHITELIST) {
            List<PopularVideoItem> items = youtube.getMostPopularByCategory(category.getId());
            writer.upsertCategory(category, items);
            log.info("[추천배치] 발굴 완료 - category={}, 수집 {}건", category, items.size());
        }
    }

    public void cleanupOrphans() {
        int removed = writer.cleanupOrphanChannels();
        log.info("[추천배치] 고아 채널 정리 - 삭제 {}건", removed);
    }

    public void classify() {
        List<String> ids = channelPoolRepository.findBySubscriberCountIsNull().stream()
            .map(ChannelPool::getYoutubeChannelId).toList();
        if (ids.isEmpty()) return;
        Map<String, Long> subs = youtube.getChannelStats(ids).stream()
            .filter(s -> s.subscriberCount() != null)
            .collect(Collectors.toMap(ChannelStat::channelId, ChannelStat::subscriberCount));
        writer.applyStats(subs);
        log.info("[추천배치] 체급분류 완료 - 대상 {}건", ids.size());
    }

    public void collectLeaders() {
        List<ChannelPool> leaders = channelPoolRepository.findByIsLeaderTrue();
        for (ChannelPool channel : leaders) {
            List<PopularVideoItem> items = youtube.getLeaderActivities(channel.getYoutubeChannelId());
            writer.upsertLeaderVideos(channel, items);
            log.info("[추천배치] 리더 최신영상 수집 - channel={}, 수집 {}건", channel.getYoutubeChannelId(), items.size());
        }
    }
}
