package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.YoutubeApiKeyUtil;
import channeling.be.global.infrastructure.youtube.dto.model.ChannelStat;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendPoolCollectorTest {

    @Mock YoutubeApiKeyUtil youtube;
    @Mock ChannelPoolRepository channelPoolRepository;
    @Mock PoolVideoRepository poolVideoRepository;
    @InjectMocks RecommendPoolCollector collector;

    @Test
    void classify_marksLeaderWhenSubscriberOverThreshold() {
        ChannelPool small = ChannelPool.builder().youtubeChannelId("c1").category(VideoCategory.GAMING).isLeader(false).build();
        ChannelPool big = ChannelPool.builder().youtubeChannelId("c2").category(VideoCategory.GAMING).isLeader(false).build();
        given(channelPoolRepository.findBySubscriberCountIsNull()).willReturn(List.of(small, big));
        given(youtube.getChannelStats(any())).willReturn(List.of(
            new ChannelStat("c1", 1000L),
            new ChannelStat("c2", 600_000L)
        ));

        collector.classify();

        assertThat(small.getSubscriberCount()).isEqualTo(1000L);
        assertThat(small.isLeader()).isFalse();
        assertThat(big.getSubscriberCount()).isEqualTo(600_000L);
        assertThat(big.isLeader()).isTrue();
    }

    @Test
    void discover_insertsNewVideoAndChannelOncePerId() {
        given(youtube.getMostPopularByCategory(anyString())).willReturn(List.of());
        given(youtube.getMostPopularByCategory(VideoCategory.GAMING.getId())).willReturn(List.of(
            new PopularVideoItem("v1", "t", "thumb", 100L, LocalDateTime.now(), "c1", "chan", null)
        ));
        given(channelPoolRepository.findByYoutubeChannelId("c1")).willReturn(Optional.empty());
        lenient().when(channelPoolRepository.save(any())).thenAnswer(i -> i.getArgument(0));
        given(poolVideoRepository.findByYoutubeVideoId("v1")).willReturn(Optional.empty());

        collector.discover();

        verify(channelPoolRepository).save(any(ChannelPool.class));
        verify(poolVideoRepository).save(any(PoolVideo.class));
    }
}
