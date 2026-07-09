package channeling.be.domain.recommend.presentation.dto;

import channeling.be.domain.recommend.domain.PoolVideo;

import java.util.List;

public class RecommendConverter {

    public static List<RecommendResDTO.RivalVideo> toRivalVideoList(List<PoolVideo> videos) {
        return videos.stream().map(RecommendConverter::toRivalVideo).toList();
    }

    public static List<RecommendResDTO.LeaderVideo> toLeaderVideoList(List<PoolVideo> videos) {
        return videos.stream().map(RecommendConverter::toLeaderVideo).toList();
    }

    private static RecommendResDTO.RivalVideo toRivalVideo(PoolVideo v) {
        return RecommendResDTO.RivalVideo.builder()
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

    private static RecommendResDTO.LeaderVideo toLeaderVideo(PoolVideo v) {
        return RecommendResDTO.LeaderVideo.builder()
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
