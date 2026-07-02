package channeling.be.domain.recommend.presentation;

import channeling.be.domain.recommend.domain.PoolVideo;
import lombok.Builder;

import java.time.LocalDateTime;
import java.util.List;

public class RecommendResDTO {

    @Builder
    public record RivalVideo(
        Long poolVideoId, String youtubeVideoId, String title, String thumbnail,
        Long viewCount, LocalDateTime publishedAt, String channelTitle, String channelThumbnail
    ) {
        public static RivalVideo from(PoolVideo v) {
            return RivalVideo.builder()
                .poolVideoId(v.getId())
                .youtubeVideoId(v.getYoutubeVideoId())
                .title(v.getTitle())
                .thumbnail(v.getThumbnail())
                .viewCount(v.getViewCount())
                .publishedAt(v.getPublishedAt())
                .channelTitle(v.getChannelPool().getChannelTitle())
                .channelThumbnail(v.getChannelPool().getThumbnail())
                .build();
        }
    }

    public static List<RivalVideo> from(List<PoolVideo> videos) {
        return videos.stream().map(RivalVideo::from).toList();
    }

    @Builder
    public record LeaderVideo(
        Long poolVideoId, String youtubeVideoId, String title, String thumbnail,
        LocalDateTime publishedAt, String channelTitle, String channelThumbnail
    ) {
        public static LeaderVideo from(PoolVideo v) {
            return LeaderVideo.builder()
                .poolVideoId(v.getId())
                .youtubeVideoId(v.getYoutubeVideoId())
                .title(v.getTitle())
                .thumbnail(v.getThumbnail())
                .publishedAt(v.getPublishedAt())
                .channelTitle(v.getChannelPool().getChannelTitle())
                .channelThumbnail(v.getChannelPool().getThumbnail())
                .build();
        }
    }

    public static List<LeaderVideo> fromLeaders(List<PoolVideo> videos) {
        return videos.stream().map(LeaderVideo::from).toList();
    }
}
