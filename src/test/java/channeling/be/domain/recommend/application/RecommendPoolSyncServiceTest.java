package channeling.be.domain.recommend.application;

import channeling.be.domain.recommend.domain.ChannelPool;
import channeling.be.domain.recommend.domain.repository.ChannelPoolRepository;
import channeling.be.domain.video.domain.VideoCategory;
import channeling.be.global.infrastructure.youtube.YoutubeApiKeyUtil;
import channeling.be.global.infrastructure.youtube.dto.model.ChannelStat;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendPoolSyncServiceTest {

    @Mock YoutubeApiKeyUtil youtube;
    @Mock ChannelPoolRepository channelPoolRepository;
    @Mock RecommendPoolWriter writer;
    @InjectMocks
    RecommendPoolSyncService recommendPoolSyncService;

    @Test
    void discover_fetchesEachCategoryAndDelegatesToWriter() {
        given(youtube.getMostPopularByCategory(anyString())).willReturn(List.of());
        List<PopularVideoItem> gaming = List.of(
            new PopularVideoItem("v1", "t", "thumb", 100L, LocalDateTime.now(), "c1", "chan", null)
        );
        given(youtube.getMostPopularByCategory(VideoCategory.GAMING.getId())).willReturn(gaming);

        recommendPoolSyncService.discover();

        // 화이트리스트 전 카테고리를 조회하고, 각 카테고리 결과를 writer에 위임
        verify(youtube).getMostPopularByCategory(VideoCategory.GAMING.getId());
        verify(writer).upsertCategory(VideoCategory.GAMING, gaming);
        verify(writer, org.mockito.Mockito.times(RecommendPoolSyncService.WHITELIST.size()))
            .upsertCategory(any(VideoCategory.class), any());
    }

    @Test
    void classify_fetchesStatsAndDelegatesNonNullSubsToWriter() {
        ChannelPool c1 = ChannelPool.builder().youtubeChannelId("c1").category(VideoCategory.GAMING).isLeader(false).build();
        ChannelPool c2 = ChannelPool.builder().youtubeChannelId("c2").category(VideoCategory.GAMING).isLeader(false).build();
        given(channelPoolRepository.findBySubscriberCountIsNull()).willReturn(List.of(c1, c2));
        given(youtube.getChannelStats(List.of("c1", "c2"))).willReturn(List.of(
            new ChannelStat("c1", 1000L),
            new ChannelStat("c2", null)   // 구독자수 없는 채널은 맵에서 제외돼야 함
        ));

        recommendPoolSyncService.classify();

        ArgumentCaptor<java.util.Map<String, Long>> captor = ArgumentCaptor.forClass(java.util.Map.class);
        verify(writer).applyStats(captor.capture());
        assertThat(captor.getValue()).containsOnly(org.assertj.core.api.Assertions.entry("c1", 1000L));
    }

    @Test
    void classify_skipsWhenNoPendingChannel() {
        given(channelPoolRepository.findBySubscriberCountIsNull()).willReturn(List.of());

        recommendPoolSyncService.classify();

        verify(youtube, org.mockito.Mockito.never()).getChannelStats(any());
        verify(writer, org.mockito.Mockito.never()).applyStats(any());
    }

    @Test
    void collectLeaders_fetchesActivitiesPerLeaderAndDelegatesToWriter() {
        ChannelPool leader = ChannelPool.builder()
            .youtubeChannelId("c1").category(VideoCategory.GAMING).isLeader(true).build();
        given(channelPoolRepository.findByIsLeaderTrue()).willReturn(List.of(leader));
        List<PopularVideoItem> uploads = List.of(
            new PopularVideoItem("v1", "t", "thumb", null, LocalDateTime.now(), "c1", "chan", null)
        );
        given(youtube.getLeaderActivities("c1")).willReturn(uploads);

        recommendPoolSyncService.collectLeaders();

        verify(youtube).getLeaderActivities("c1");
        verify(writer).upsertLeaderVideos(leader, uploads);
    }
}
