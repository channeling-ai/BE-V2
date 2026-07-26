package channeling.be.domain.dummy.infrastructure;

import channeling.be.domain.dummy.presentation.dto.DummyReportResDTO;
import channeling.be.global.infrastructure.llm.LlmResDto;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 더미 리포트 생성을 FastAPI에 동기 REST로 위임한다.
 * Kafka를 쓰지 않는 이유: 익명 요청이라 SSE 구독 채널이 없어 결과를 되돌려줄 경로가 없고,
 * request-reply 상관관계를 따로 구현하는 비용이 체험 기능에 과하기 때문.
 */
@Component
@Slf4j
public class DummyReportLlmClient {

    private final ObjectMapper objectMapper;
    private final RestTemplate restTemplate;

    @Value("${FASTAPI_URL:http://localhost:8000}")
    private String baseFastApiUrl;

    // 동기 LLM 생성은 수 분이 걸릴 수 있어, 짧은 타임아웃의 공용 RestTemplate 대신 전용 빈을 쓴다.
    public DummyReportLlmClient(ObjectMapper objectMapper,
                                @Qualifier("dummyReportRestTemplate") RestTemplate restTemplate) {
        this.objectMapper = objectMapper;
        this.restTemplate = restTemplate;
    }

    /**
     * 생성 결과와 그 생성에 실제로 든 비용.
     * 비용은 일일 예산 누적에만 쓰고 응답·캐시에는 싣지 않는다 — 체험 사용자에게 보일 값이 아니다.
     */
    public record GenerationOutcome(DummyReportResDTO.Result result, double costUsd) {
    }

    /**
     * @return 4개 blob이 담긴 결과 + 비용
     * @throws DummyReportGenerationException FastAPI 호출/응답 파싱 실패, 또는 isSuccess=false
     */
    public GenerationOutcome generate(String youtubeVideoId) {
        String url = baseFastApiUrl + "/dummy-report";

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<Map<String, String>> request =
                new HttpEntity<>(Map.of("youtube_video_id", youtubeVideoId), headers);

        String body;
        try {
            body = restTemplate.postForEntity(url, request, String.class).getBody();
        } catch (Exception e) {
            log.error("🚨 FastAPI 더미 리포트 요청 실패 - videoId: {}, url: {}", youtubeVideoId, url, e);
            throw new DummyReportGenerationException("FastAPI 더미 리포트 요청 실패", e);
        }

        LlmResDto.ApiResDto<JsonNode> response;
        try {
            response = objectMapper.readValue(body, new TypeReference<>() {});
        } catch (Exception e) {
            log.error("🚨 FastAPI 더미 리포트 응답 파싱 실패 - videoId: {}, body: {}", youtubeVideoId, body, e);
            throw new DummyReportGenerationException("FastAPI 더미 리포트 응답 파싱 실패", e);
        }

        if (response == null || !response.isSuccess() || response.result() == null) {
            log.error("🚨 FastAPI 더미 리포트 실패 응답 - videoId: {}, body: {}", youtubeVideoId, body);
            throw new DummyReportGenerationException("FastAPI가 더미 리포트 생성에 실패했습니다");
        }

        JsonNode result = response.result();
        return new GenerationOutcome(
                new DummyReportResDTO.Result(
                        youtubeVideoId,
                        DummyReportResDTO.Source.GENERATED,
                        readVideo(result.get("video"), youtubeVideoId),
                        result.get("summary"),
                        result.get("comment_analysis"),
                        result.get("metrics"),
                        result.get("algorithm_optimization"),
                        result.get("overview_summary")
                ),
                readCostUsd(result.get("cost"), youtubeVideoId)
        );
    }

    /**
     * FastAPI가 집계한 이번 생성의 비용(USD).
     * 값이 없거나 형식이 어긋나도 리포트는 유효하므로 실패시키지 않고 0으로 둔다 —
     * 다만 예산이 그만큼 늦게 차므로 로그를 남긴다.
     */
    private double readCostUsd(JsonNode cost, String youtubeVideoId) {
        if (cost == null || cost.isNull() || !cost.hasNonNull("usd")) {
            log.warn("FastAPI 더미 리포트 응답에 cost.usd가 없습니다 — 예산에 0으로 반영 - videoId: {}", youtubeVideoId);
            return 0.0;
        }
        return cost.get("usd").asDouble(0.0);
    }

    /**
     * FastAPI가 함께 내려주는 영상 메타(snake_case). 리포트 생성일자는 백엔드가 채운다.
     * 메타가 없거나 형식이 어긋나도 리포트 본문은 유효하므로, 실패시키지 않고 null로 둔다.
     */
    private DummyReportResDTO.VideoInfo readVideo(JsonNode video, String youtubeVideoId) {
        if (video == null || video.isNull()) {
            log.warn("FastAPI 더미 리포트 응답에 video 메타가 없습니다 - videoId: {}", youtubeVideoId);
            return null;
        }
        try {
            return objectMapper.treeToValue(video, DummyReportResDTO.VideoInfo.class)
                    .withCreatedAt(LocalDateTime.now());
        } catch (Exception e) {
            log.warn("FastAPI 더미 리포트 video 메타 파싱 실패 - videoId: {}", youtubeVideoId, e);
            return null;
        }
    }

    public static class DummyReportGenerationException extends RuntimeException {
        public DummyReportGenerationException(String message) {
            super(message);
        }

        public DummyReportGenerationException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
