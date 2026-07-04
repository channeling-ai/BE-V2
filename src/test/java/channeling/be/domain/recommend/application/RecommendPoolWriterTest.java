package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendPoolWriterTest {

    @Mock ChannelPoolRepository channelPoolRepository;
    @Mock PoolVideoRepository poolVideoRepository;
    @InjectMocks RecommendPoolWriter writer;

    @Test
    void applyStats_marksLeaderWhenSubscriberOverThreshold() {
        ChannelPool small = ChannelPool.builder().youtubeChannelId("c1").category(VideoCategory.GAMING).isLeader(false).build();
        ChannelPool big = ChannelPool.builder().youtubeChannelId("c2").category(VideoCategory.GAMING).isLeader(false).build();
        given(channelPoolRepository.findBySubscriberCountIsNull()).willReturn(List.of(small, big));

        writer.applyStats(Map.of("c1", 1000L, "c2", 600_000L));

        assertThat(small.getSubscriberCount()).isEqualTo(1000L);
        assertThat(small.isLeader()).isFalse();
        assertThat(big.getSubscriberCount()).isEqualTo(600_000L);
        assertThat(big.isLeader()).isTrue();
    }

    @Test
    void upsertCategory_insertsNewVideoAndChannelOncePerId() {
        given(channelPoolRepository.findByYoutubeChannelId("c1")).willReturn(Optional.empty());
        given(channelPoolRepository.save(any())).willAnswer(i -> i.getArgument(0));
        given(poolVideoRepository.findByYoutubeVideoId("v1")).willReturn(Optional.empty());

        writer.upsertCategory(VideoCategory.GAMING, List.of(
            new PopularVideoItem("v1", "t", "thumb", 100L, LocalDateTime.now(), "c1", "chan", null)
        ));

        verify(poolVideoRepository).deleteByCategoryAndSource(VideoCategory.GAMING, RecommendSource.RIVAL);
        verify(channelPoolRepository).save(any(ChannelPool.class));
        verify(poolVideoRepository).save(any(PoolVideo.class));
    }

    @Test
    void upsertCategory_skipsDeleteWhenItemsEmpty() {
        writer.upsertCategory(VideoCategory.GAMING, List.of());

        verify(poolVideoRepository, org.mockito.Mockito.never())
            .deleteByCategoryAndSource(any(), any());
    }

    @Test
    void upsertLeaderVideos_insertsNewVideoWithLeaderSource() {
        ChannelPool leader = ChannelPool.builder()
            .youtubeChannelId("c1").category(VideoCategory.GAMING).isLeader(true).build();
        given(poolVideoRepository.findByYoutubeVideoId("v1")).willReturn(Optional.empty());

        writer.upsertLeaderVideos(leader, List.of(
            new PopularVideoItem("v1", "t", "thumb", null, LocalDateTime.now(), "c1", "chan", null)
        ));

        ArgumentCaptor<PoolVideo> captor = ArgumentCaptor.forClass(PoolVideo.class);
        verify(poolVideoRepository).save(captor.capture());
        assertThat(captor.getValue().getSource()).isEqualTo(RecommendSource.LEADER);
        assertThat(captor.getValue().getCategory()).isEqualTo(VideoCategory.GAMING);
    }
}
