package channeling.be.domain.dashboard.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.dashboard.application.DashboardService;
import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionDetail;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@RequestMapping("/dashboards")
public class DashboardController implements DashboardSwagger {

    private final DashboardService dashboardService;

    @Override
    @GetMapping("/metadata")
    public ApiResponse<ChannelMetadata> getChannelMetadata(@LoginMember Member member) {
        return ApiResponse.onSuccess(dashboardService.getChannelMetadata(member));
    }

    @Override
    @GetMapping("/graph")
    public ApiResponse<ChannelGraphList> getChannelGraph(
            @RequestParam(value = "period", defaultValue = "WEEK") PeriodType period,
            @LoginMember Member member) {
        return ApiResponse.onSuccess(dashboardService.getChannelGraph(member, period));
    }

    @Override
    @GetMapping("/suggestions")
    public ApiResponse<SuggestionList> getSuggestions(@LoginMember Member member) {
        return ApiResponse.onSuccess(dashboardService.getSuggestions(member));
    }

    @Override
    @GetMapping("/suggestions/{suggestionId}")
    public ApiResponse<SuggestionDetail> getSuggestionDetail(
            @PathVariable("suggestionId") Long suggestionId,
            @LoginMember Member member) {
        return ApiResponse.onSuccess(dashboardService.getSuggestionDetail(member, suggestionId));
    }
}
