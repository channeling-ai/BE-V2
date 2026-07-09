package channeling.be.domain.recommend.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class RecommendServiceImpl implements RecommendService {

    private static final double RIVAL_BAND_LOW = 0.8;
    private static final double RIVAL_BAND_HIGH = 3.0;
    private static final int RIVAL_LIMIT = 5;
    private static final int LEADER_LIMIT = 5;

    private final ChannelRepository channelRepository;
    private final PoolVideoRepository poolVideoRepository;

    @Override
    public List<PoolVideo> getRivalVideos(Member member) {
        Optional<Channel> channelOpt = channelRepository.findByMember(member);
        if (channelOpt.isEmpty()) return List.of();

        Channel channel = channelOpt.get();
        VideoCategory category = channel.getChannelHashTag();
        Long subscribe = channel.getSubscribe();
        if (category == null || category == VideoCategory.NONE || subscribe == null || subscribe <= 0) {
            return List.of();
        }

        long min = (long) (subscribe * RIVAL_BAND_LOW);
        long max = (long) (subscribe * RIVAL_BAND_HIGH);
        return poolVideoRepository
            .findByCategoryAndSourceAndChannelPool_SubscriberCountBetweenOrderByViewCountDesc(
                category, RecommendSource.RIVAL, min, max, PageRequest.of(0, RIVAL_LIMIT));
    }

    @Override
    public List<PoolVideo> getLeaderVideos(Member member) {
        Optional<Channel> channelOpt = channelRepository.findByMember(member);
        if (channelOpt.isEmpty()) return List.of();

        VideoCategory category = channelOpt.get().getChannelHashTag();
        if (category == null || category == VideoCategory.NONE) return List.of();

        List<PoolVideo> leaderVideos = poolVideoRepository.findByCategoryAndSourceOrderByPublishedAtDesc(
            category, RecommendSource.LEADER, PageRequest.of(0, LEADER_LIMIT));

        int shortage = LEADER_LIMIT - leaderVideos.size();
        if (shortage <= 0) return leaderVideos;

        List<Long> excludedChannelIds = leaderVideos.stream()
            .map(v -> v.getChannelPool().getId())
            .distinct()
            .toList();
        if (excludedChannelIds.isEmpty()) excludedChannelIds = List.of(-1L);

        List<PoolVideo> fallbackVideos = poolVideoRepository
            .findByCategoryAndSourceAndChannelPool_IdNotInOrderByChannelPool_SubscriberCountDesc(
                category, RecommendSource.RIVAL, excludedChannelIds, PageRequest.of(0, shortage));

        return Stream.concat(leaderVideos.stream(), fallbackVideos.stream()).toList();
    }
}
