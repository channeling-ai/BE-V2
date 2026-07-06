package channeling.be.global.infrastructure.youtube.dto.model;

import java.time.LocalDateTime;

public record PopularVideoItem(
    String videoId, String title, String thumbnail, Long viewCount,
    LocalDateTime publishedAt, String channelId, String channelTitle, String channelThumbnail
) {}
