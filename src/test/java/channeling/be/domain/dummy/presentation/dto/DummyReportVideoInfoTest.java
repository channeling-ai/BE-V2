package channeling.be.domain.dummy.presentation.dto;

import channeling.be.domain.video.domain.VideoType;
import channeling.be.domain.video.presentaion.VideoResDTO;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class DummyReportVideoInfoTest {

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @Test
    void 응답_필드명이_일반_리포트의_ReportVideoInfo와_일치한다() throws Exception {
        var dummy = new DummyReportResDTO.VideoInfo(
                "제목", "https://thumb", VideoType.LONG,
                LocalDateTime.of(2026, 1, 2, 3, 4, 5), "채널", LocalDateTime.of(2026, 7, 26, 0, 0, 0));
        var report = new VideoResDTO.ReportVideoInfo(
                1L, "yt", "제목", "https://thumb", null, VideoType.LONG, 1L,
                LocalDateTime.of(2026, 1, 2, 3, 4, 5), "채널", null);

        ObjectNode dummyJson = objectMapper.valueToTree(dummy);
        ObjectNode reportJson = objectMapper.valueToTree(report);

        // 더미가 내려주는 모든 키는 일반 리포트에도 같은 값으로 존재해야 한다 (createdAt은 더미 전용)
        dummyJson.fieldNames().forEachRemaining(field -> {
            if (field.equals("createdAt")) return;
            assertThat(reportJson.has(field))
                    .as("ReportVideoInfo에 없는 필드명: %s", field)
                    .isTrue();
            assertThat(dummyJson.get(field)).isEqualTo(reportJson.get(field));
        });
    }

    @Test
    void FastAPI_snake_case_페이로드를_읽는다() throws Exception {
        String python = """
                {"video_title":"제목","video_thumbnail_url":"https://thumb","video_type":"SHORTS",
                 "video_created_date":"2026-01-02T03:04:05","channel_name":"채널"}""";

        var video = objectMapper.readValue(python, DummyReportResDTO.VideoInfo.class);

        assertThat(video.videoTitle()).isEqualTo("제목");
        assertThat(video.videoThumbnailUrl()).isEqualTo("https://thumb");
        assertThat(video.videoType()).isEqualTo(VideoType.SHORTS);
        assertThat(video.videoCreatedDate()).isEqualTo(LocalDateTime.of(2026, 1, 2, 3, 4, 5));
        assertThat(video.ChannelName()).isEqualTo("채널");
        assertThat(video.createdAt()).isNull(); // 리포트 생성일자는 백엔드가 채운다
    }
}
