package channeling.be.domain.video.presentaion;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.report.application.ReportService;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.domain.video.application.VideoService;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RequiredArgsConstructor
@RestController
@RequestMapping("/videos")
public class VideoController implements VideoSwagger {

    private final VideoService videoService;
    private final ReportService reportService;

    @Override
    @GetMapping("/search")
    public ApiResponse<VideoResDTO.ReportVideoInfo> searchVideoByUrl(
            @RequestParam("url") String url,
            @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(VideoResDTO.ReportVideoInfo.from(videoService.checkVideoUrlWithMember(loginMember, url)));
    }

    @Override
    @GetMapping("/{video-id}")
    public ApiResponse<VideoResDTO.ReportVideoInfo> getVideoInfo(Long videoId, @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(VideoResDTO.ReportVideoInfo.from(videoService.checkVideoWithMember(videoId, loginMember)));
    }

    @Override
    @GetMapping("/{video-id}/reports")
    public ApiResponse<ReportResDto.ReportListRes> getReportList(
            @PathVariable("video-id") Long videoId,
            @RequestParam(value = "page", defaultValue = "1") int page,
            @RequestParam(value = "size", defaultValue = "8") int size,
            @LoginMember Member loginMember) {
        return ApiResponse.onSuccess(reportService.getReportListByVideo(loginMember, videoId, page, size));
    }
}
