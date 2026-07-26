package channeling.be.domain.dummy.presentation.dto;

import channeling.be.domain.video.domain.VideoType;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

public class DummyReportResDTO {

    /** 결과가 어디서 왔는지 — 캐시 적중률 관찰용. 응답 shape은 출처와 무관하게 동일하다. */
    public enum Source {
        /** 추천 리포트 테이블에 이미 있던 결과 (LLM 0회, 최고 품질) */
        RECOMMEND,
        /** 더미 Redis 캐시 적중 (LLM 0회) */
        CACHE,
        /** 이번 요청에서 FastAPI가 생성 */
        GENERATED
    }

    /**
     * VIDEO 섹션 응답 — 필드명은 일반 리포트의 VideoResDTO.ReportVideoInfo와 일치시킨다.
     * (ChannelName의 대문자 시작도 그쪽 JSON 키를 그대로 따른 것이다.)
     * FastAPI는 snake_case로 내려주므로 @JsonAlias로 읽고, 응답은 camelCase로 나간다.
     */
    public record VideoInfo(
            @Schema(description = "비디오 제목")
            @JsonAlias("video_title")
            String videoTitle,

            @Schema(description = "비디오 썸네일 URL")
            @JsonAlias("video_thumbnail_url")
            String videoThumbnailUrl,

            @Schema(description = "롱폼/숏폼 구분 (LONG: 롱폼, SHORTS: 숏폼)")
            @JsonAlias("video_type")
            VideoType videoType,

            @Schema(description = "비디오 업로드 날짜")
            @JsonAlias("video_created_date")
            LocalDateTime videoCreatedDate,

            @Schema(description = "채널 이름")
            @JsonProperty("ChannelName")
            @JsonAlias("channel_name")
            String ChannelName,

            @Schema(description = "리포트 생성 날짜")
            LocalDateTime createdAt
    ) {
        public VideoInfo withCreatedAt(LocalDateTime createdAt) {
            return new VideoInfo(videoTitle, videoThumbnailUrl, videoType, videoCreatedDate, ChannelName, createdAt);
        }
    }

    /**
     * 추천 리포트와 동일한 blob 구조(4개 본문 + 개요 요약) + 영상 메타.
     * 두 출처(추천 테이블 jsonb / FastAPI 응답)가 같은 shape이므로 blob은 파싱 없이 JsonNode로 그대로 통과시킨다.
     * 아래 snake_case @JsonProperty는 Redis 캐시 직렬화 전용이다 — 컨트롤러는 Result가 아니라
     * 섹션별로 변환된 응답(ReportResDto.*)을 반환하므로 프론트 계약과 무관하다.
     */
    public record Result(
            String youtubeVideoId,
            Source source,
            VideoInfo video,
            JsonNode summary,
            @JsonProperty("comment_analysis")
            JsonNode commentAnalysis,
            JsonNode metrics,
            @JsonProperty("algorithm_optimization")
            JsonNode algorithmOptimization,
            @JsonProperty("overview_summary")
            JsonNode overviewSummary
    ) {
        public Result withSource(Source source) {
            return new Result(youtubeVideoId, source, video, summary, commentAnalysis, metrics,
                    algorithmOptimization, overviewSummary);
        }
    }
}
