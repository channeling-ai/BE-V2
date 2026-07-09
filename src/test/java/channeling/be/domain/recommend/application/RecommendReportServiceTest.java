package channeling.be.domain.recommend.application;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import channeling.be.domain.recommend.domain.repository.PoolVideoRepository;
import channeling.be.domain.recommend.domain.repository.RecommendReportRepository;
import channeling.be.domain.recommend.presentation.dto.RecommendReportResDTO;
import channeling.be.global.infrastructure.kafka.dto.producer.RecommendReportKafkaEvent;
import channeling.be.response.exception.GeneralException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class RecommendReportServiceTest {

    @Mock PoolVideoRepository poolVideoRepository;
    @Mock RecommendReportRepository recommendReportRepository;
    @Mock RecommendReportWriter reportWriter;
    @Mock ApplicationEventPublisher eventPublisher;
    @InjectMocks RecommendReportServiceImpl recommendReportService;

    private PoolVideo poolVideo(String youtubeVideoId) {
        return PoolVideo.builder().youtubeVideoId(youtubeVideoId).build();
    }

    @Test
    void generate_cacheHit_returnsIdentifiersWithoutPublishing() {
        Member member = Member.builder().build();
        given(poolVideoRepository.findById(1L)).willReturn(Optional.of(poolVideo("yt1")));
        RecommendReport completed = RecommendReport.builder()
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build();
        completed.complete("[]", "{}", "{}", "{}"); // COMPLETED + generatedAt=now(fresh)
        given(recommendReportRepository.findByYoutubeVideoId("yt1")).willReturn(Optional.of(completed));

        RecommendReportResDTO.Created result = recommendReportService.generate(member, 1L);

        assertThat(result.youtubeVideoId()).isEqualTo("yt1");
        verify(eventPublisher, never()).publishEvent(any(RecommendReportKafkaEvent.class));
    }

    @Test
    void generate_pending_returnsIdentifiersWithoutPublishing() {
        Member member = Member.builder().build();
        given(poolVideoRepository.findById(1L)).willReturn(Optional.of(poolVideo("yt1")));
        RecommendReport pending = RecommendReport.builder()
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build();
        given(recommendReportRepository.findByYoutubeVideoId("yt1")).willReturn(Optional.of(pending));

        RecommendReportResDTO.Created result = recommendReportService.generate(member, 1L);

        assertThat(result.youtubeVideoId()).isEqualTo("yt1");
        verify(eventPublisher, never()).publishEvent(any(RecommendReportKafkaEvent.class));
    }

    @Test
    void generate_cacheMiss_insertsPendingAndPublishes() {
        Member member = Member.builder().build();
        given(poolVideoRepository.findById(1L)).willReturn(Optional.of(poolVideo("yt1")));
        given(recommendReportRepository.findByYoutubeVideoId("yt1")).willReturn(Optional.empty());
        given(reportWriter.insertPending("yt1", 1L)).willReturn(RecommendReport.builder()
                .youtubeVideoId("yt1")
                .status(RecommendReportStatus.PENDING)
                .build());

        RecommendReportResDTO.Created result = recommendReportService.generate(member, 1L);

        assertThat(result.youtubeVideoId()).isEqualTo("yt1");
        verify(eventPublisher).publishEvent(any(RecommendReportKafkaEvent.class));
    }

    @Test
    void generate_poolVideoNotFound_throws() {
        Member member = Member.builder().build();
        given(poolVideoRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> recommendReportService.generate(member, 99L))
                .isInstanceOf(GeneralException.class);
        verify(eventPublisher, never()).publishEvent(any(RecommendReportKafkaEvent.class));
    }
}
