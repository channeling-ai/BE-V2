package channeling.be.domain.recommend.presentation.dto;

import lombok.Builder;

import java.time.LocalDateTime;

public class RecommendResDTO {

    @Builder
    public record RivalVideo(
        Long poolVideoId, String youtubeVideoId, String title, String thumbnail,
        Long viewCount, LocalDateTime publishedAt, String channelTitle, String channelThumbnail
    ) {
    }

    @Builder
    public record LeaderVideo(
        Long poolVideoId, String youtubeVideoId, String title, String thumbnail,
        LocalDateTime publishedAt, String channelTitle, String channelThumbnail
    ) {
    }
}
