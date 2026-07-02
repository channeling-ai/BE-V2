package channeling.be.global.infrastructure.youtube;

import channeling.be.global.infrastructure.youtube.dto.model.ChannelStat;
import channeling.be.global.infrastructure.youtube.dto.model.PopularVideoItem;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
public class YoutubeApiKeyUtil {

    private static final String BASE = "https://www.googleapis.com/youtube/v3";
    private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(5);

    private final String apiKey;
    private final HttpClient client = HttpClient.newBuilder()
        .connectTimeout(CONNECT_TIMEOUT)
        .build();
    private final ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());

    public YoutubeApiKeyUtil(@Value("${YOUTUBE_API_KEY:}") String apiKey) {
        this.apiKey = apiKey;
    }

    public List<PopularVideoItem> getMostPopularByCategory(String categoryId) {
        String url = UriComponentsBuilder.fromUriString(BASE + "/videos")
            .queryParam("part", "snippet,statistics")
            .queryParam("chart", "mostPopular")
            .queryParam("videoCategoryId", categoryId)
            .queryParam("regionCode", "KR")
            .queryParam("maxResults", 50)
            .queryParam("key", apiKey)
            .build().toUriString();

        List<PopularVideoItem> result = new ArrayList<>();
        try {
            JsonNode root = get(url);
            for (JsonNode item : root.path("items")) {
                JsonNode s = item.path("snippet");
                JsonNode st = item.path("statistics");
                result.add(new PopularVideoItem(
                    item.path("id").asText(null),
                    s.path("title").asText(null),
                    thumb(s.path("thumbnails")),
                    st.path("viewCount").isMissingNode() ? null : st.path("viewCount").asLong(),
                    parseTime(s.path("publishedAt").asText(null)),
                    s.path("channelId").asText(null),
                    s.path("channelTitle").asText(null),
                    null
                ));
            }
        } catch (Exception e) {
            log.error("🚨 mostPopular 조회 실패 - categoryId: {}, 오류: {}", categoryId, e.getMessage(), e);
        }
        return result;
    }

    public List<ChannelStat> getChannelStats(List<String> channelIds) {
        List<ChannelStat> result = new ArrayList<>();
        int batchSize = 50;
        for (int i = 0; i < channelIds.size(); i += batchSize) {
            List<String> batch = channelIds.subList(i, Math.min(i + batchSize, channelIds.size()));
            String url = UriComponentsBuilder.fromUriString(BASE + "/channels")
                .queryParam("part", "statistics")
                .queryParam("id", String.join(",", batch))
                .queryParam("key", apiKey)
                .build().toUriString();
            try {
                JsonNode root = get(url);
                for (JsonNode item : root.path("items")) {
                    JsonNode st = item.path("statistics");
                    result.add(new ChannelStat(
                        item.path("id").asText(null),
                        st.path("subscriberCount").isMissingNode() ? null : st.path("subscriberCount").asLong()
                    ));
                }
            } catch (Exception e) {
                log.error("🚨 channels.list 조회 실패 - batch 시작 {}, 오류: {}", i, e.getMessage(), e);
            }
        }
        return result;
    }

    public List<PopularVideoItem> getLeaderActivities(String channelId) {
        String url = UriComponentsBuilder.fromUriString(BASE + "/activities")
            .queryParam("part", "snippet,contentDetails")
            .queryParam("channelId", channelId)
            .queryParam("maxResults", 5)
            .queryParam("key", apiKey)
            .build().toUriString();

        List<PopularVideoItem> result = new ArrayList<>();
        try {
            JsonNode root = get(url);
            for (JsonNode item : root.path("items")) {
                String videoId = item.path("contentDetails").path("upload").path("videoId").asText(null);
                if (videoId == null) continue; // 업로드 활동만 수집(좋아요/구독 등 제외)
                JsonNode s = item.path("snippet");
                result.add(new PopularVideoItem(
                    videoId,
                    s.path("title").asText(null),
                    thumb(s.path("thumbnails")),
                    null,
                    parseTime(s.path("publishedAt").asText(null)),
                    s.path("channelId").asText(null),
                    s.path("channelTitle").asText(null),
                    null
                ));
            }
        } catch (Exception e) {
            log.error("🚨 activities.list 조회 실패 - channelId: {}, 오류: {}", channelId, e.getMessage(), e);
        }
        return result;
    }

    private JsonNode get(String url) throws Exception {
        log.info("[YouTube API-KEY] 요청 URL: {}", url.replace(apiKey, "***"));
        HttpRequest request = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(REQUEST_TIMEOUT)
            .GET()
            .build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException(
                "YouTube API 응답 오류 - status: " + response.statusCode() + ", body: " + response.body());
        }
        return mapper.readTree(response.body());
    }

    private String thumb(JsonNode thumbnails) {
        for (String q : List.of("high", "medium", "default")) {
            JsonNode n = thumbnails.path(q).path("url");
            if (!n.isMissingNode()) return n.asText();
        }
        return null;
    }

    private LocalDateTime parseTime(String iso) {
        if (iso == null) return null;
        return OffsetDateTime.parse(iso).toLocalDateTime();
    }
}
