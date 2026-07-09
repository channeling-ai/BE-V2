package channeling.be.domain.recommend.application;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendServiceTest {

    @Mock ChannelRepository channelRepository;
    @Mock PoolVideoRepository poolVideoRepository;
    @InjectMocks RecommendServiceImpl recommendService;

    @Test
    void getRivalVideos_computesBandFromSubscriberCount() {
        Member member = Member.builder().build();
        Channel channel = Channel.builder().channelHashTag(VideoCategory.GAMING).subscribe(10_000L).build();
        given(channelRepository.findByMember(member)).willReturn(Optional.of(channel));
        given(poolVideoRepository.findByCategoryAndSourceAndChannelPool_SubscriberCountBetweenOrderByViewCountDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.RIVAL), any(), any(), any()))
            .willReturn(List.of());

        recommendService.getRivalVideos(member);

        ArgumentCaptor<Long> min = ArgumentCaptor.forClass(Long.class);
        ArgumentCaptor<Long> max = ArgumentCaptor.forClass(Long.class);
        verify(poolVideoRepository).findByCategoryAndSourceAndChannelPool_SubscriberCountBetweenOrderByViewCountDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.RIVAL), min.capture(), max.capture(), any());
        assertThat(min.getValue()).isEqualTo(8_000L);   // 10000 * 0.8
        assertThat(max.getValue()).isEqualTo(30_000L);  // 10000 * 3.0
    }

    @Test
    void getRivalVideos_returnsEmptyWhenNoChannel() {
        Member member = Member.builder().build();
        given(channelRepository.findByMember(member)).willReturn(Optional.empty());

        List<PoolVideo> result = recommendService.getRivalVideos(member);

        assertThat(result).isEmpty();
    }

    @Test
    void getLeaderVideos_queriesByCategoryAndLeaderSource() {
        Member member = Member.builder().build();
        Channel channel = Channel.builder().channelHashTag(VideoCategory.GAMING).subscribe(10_000L).build();
        given(channelRepository.findByMember(member)).willReturn(Optional.of(channel));
        given(poolVideoRepository.findByCategoryAndSourceOrderByPublishedAtDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.LEADER), any()))
            .willReturn(List.of());
        given(poolVideoRepository.findByCategoryAndSourceAndChannelPool_IdNotInOrderByChannelPool_SubscriberCountDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.RIVAL), any(), any()))
            .willReturn(List.of());

        recommendService.getLeaderVideos(member);

        verify(poolVideoRepository).findByCategoryAndSourceOrderByPublishedAtDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.LEADER), any());
    }

    @Test
    void getLeaderVideos_fallsBackToRivalWhenLeaderVideosAreShort() {
        Member member = Member.builder().build();
        Channel channel = Channel.builder().channelHashTag(VideoCategory.GAMING).subscribe(10_000L).build();
        given(channelRepository.findByMember(member)).willReturn(Optional.of(channel));

        PoolVideo leaderVideo = mock(PoolVideo.class);
        ChannelPool leaderChannel = mock(ChannelPool.class);
        given(leaderChannel.getId()).willReturn(1L);
        given(leaderVideo.getChannelPool()).willReturn(leaderChannel);
        given(poolVideoRepository.findByCategoryAndSourceOrderByPublishedAtDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.LEADER), any()))
            .willReturn(List.of(leaderVideo));

        PoolVideo fallbackVideo = mock(PoolVideo.class);
        given(poolVideoRepository.findByCategoryAndSourceAndChannelPool_IdNotInOrderByChannelPool_SubscriberCountDesc(
            eq(VideoCategory.GAMING), eq(RecommendSource.RIVAL), eq(List.of(1L)), any()))
            .willReturn(List.of(fallbackVideo, fallbackVideo));

        List<PoolVideo> result = recommendService.getLeaderVideos(member);

        assertThat(result).containsExactly(leaderVideo, fallbackVideo, fallbackVideo);
    }

    @Test
    void getLeaderVideos_returnsEmptyWhenNoCategory() {
        Member member = Member.builder().build();
        Channel channel = Channel.builder().channelHashTag(VideoCategory.NONE).subscribe(10_000L).build();
        given(channelRepository.findByMember(member)).willReturn(Optional.of(channel));

        List<PoolVideo> result = recommendService.getLeaderVideos(member);

        assertThat(result).isEmpty();
    }
}
