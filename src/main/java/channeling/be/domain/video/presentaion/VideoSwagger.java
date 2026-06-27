package channeling.be.domain.video.presentaion;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "비디오 API", description = "비디오(영상) 관련 API입니다.")
public interface VideoSwagger {

    @Operation(summary = "URL로 영상 조회", description = "유튜브 URL로 내 채널의 영상을 조회합니다.")
    @GetMapping("/search")
    ApiResponse<VideoResDTO.ReportVideoInfo> searchVideoByUrl(
            @Parameter(description = "유튜브 영상 URL (URL 인코딩 필요)", example = "https%3A%2F%2Fyoutube.com%2Fwatch%3Fv%3DxxxxX")
            @RequestParam("url") String url,
            @Parameter(hidden = true) Member loginMember);

    @Operation(summary = "영상 정보 조회", description = "요청한 영상의 정보를 조회합니다.\n" +
            "응답 필드의 상세정보는 아래 [ Shemas - ReportVideoInfo ] 을 참고해주세요. (ctrl + f)")
    @GetMapping("/{video-id}")
    ApiResponse<VideoResDTO.ReportVideoInfo> getVideoInfo (
            @Parameter(description = "요청 비디오 아이디", example = "1")
            @PathVariable("video-id") Long videoId,
            @Parameter(hidden = true) Member loginMember);

    @Operation(summary = "리포트 리스트 조회", description = "특정 영상에 대한 리포트 목록을 페이지 단위로 조회합니다.")
    @GetMapping("/{video-id}/reports")
    ApiResponse<ReportResDto.ReportListRes> getReportList(
            @Parameter(description = "요청 비디오 아이디", example = "1")
            @PathVariable("video-id") Long videoId,
            @Parameter(description = "페이지 번호 (1부터 시작)", example = "1")
            @RequestParam(value = "page", defaultValue = "1") int page,
            @Parameter(description = "페이지 크기", example = "8")
            @RequestParam(value = "size", defaultValue = "8") int size,
            @Parameter(hidden = true) Member loginMember);
}
