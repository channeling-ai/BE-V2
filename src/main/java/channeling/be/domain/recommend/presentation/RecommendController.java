package channeling.be.domain.recommend.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.application.RecommendReportService;
import channeling.be.domain.recommend.application.RecommendService;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/recommend-reports")
@RequiredArgsConstructor
public class RecommendController implements RecommendSwagger {

    private final RecommendService recommendService;
    private final RecommendReportService recommendReportService;

    @Override
    @GetMapping
    public ApiResponse<List<RecommendResDTO.RivalVideo>> getRivalVideos(@LoginMember Member loginMember) {
        return ApiResponse.onSuccess(RecommendResDTO.from(recommendService.getRivalVideos(loginMember)));
    }

    @Override
    @GetMapping("/leaders")
    public ApiResponse<List<RecommendResDTO.LeaderVideo>> getLeaderVideos(@LoginMember Member loginMember) {
        return ApiResponse.onSuccess(RecommendResDTO.fromLeaders(recommendService.getLeaderVideos(loginMember)));
    }

    @Override
    @PostMapping("/{poolVideoId}/generate")
    public ApiResponse<RecommendReportResDTO.Created> generate(@LoginMember Member loginMember,
                                                               @PathVariable Long poolVideoId) {
        return ApiResponse.onSuccess(recommendReportService.generate(loginMember, poolVideoId));
    }

    @Override
    @GetMapping("/{poolVideoId}/report")
    public ApiResponse<RecommendReportResDTO.Detail> getReport(@LoginMember Member loginMember,
                                                               @PathVariable Long poolVideoId) {
        return ApiResponse.onSuccess(recommendReportService.getReport(poolVideoId));
    }
}
