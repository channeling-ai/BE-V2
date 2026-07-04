package channeling.be.domain.dashboard.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionDetail;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "대시보드 API", description = "대시보드 관련 API입니다.")
public interface DashboardSwagger {

    @Operation(summary = "대시보드 채널 메타데이터 조회 API",
            description = "로그인한 회원 채널의 최신 대시보드 기준 채널 정보와 6개 점수(등급 포함)를 조회합니다. "
                    + "대시보드가 아직 없으면 404를 반환합니다.")
    @GetMapping("/metadata")
    ApiResponse<ChannelMetadata> getChannelMetadata(
            @Parameter(hidden = true) @LoginMember Member member);

    @Operation(summary = "대시보드 채널 그래프 조회 API",
            description = "6개 스코어 전체의 시계열을 고정 개수 지점으로 샘플링해 조회합니다. 기준일(최신 dashboardDate) 기준 "
                    + "WEEK=최근 7일 4개 지점(7·5·3·0일 전), MONTH=최근 28일 5개 지점(28·21·14·7·0일 전). "
                    + "지점 날짜에 데이터가 없으면 직전 유효 점수로 carry-forward하며(이전 데이터가 전혀 없으면 null), "
                    + "대시보드가 아예 없으면 404를 반환합니다.")
    @GetMapping("/graph")
    ApiResponse<ChannelGraphList> getChannelGraph(
            @Parameter(description = "조회 기간", example = "WEEK")
            @RequestParam(value = "period", defaultValue = "WEEK") PeriodType period,
            @Parameter(hidden = true) @LoginMember Member member);

    @Operation(summary = "대시보드 suggestion 목록 조회 API",
            description = "로그인한 회원 채널의 최신 대시보드 suggestion(제안 카드) 목록을 조회합니다. "
                    + "summaryMessage는 현재 임시로 null이며, 최신 대시보드가 없거나 제안이 없으면 404를 반환합니다.")
    @GetMapping("/suggestions")
    ApiResponse<SuggestionList> getSuggestions(
            @Parameter(hidden = true) @LoginMember Member member);

    @Operation(summary = "대시보드 suggestion 상세 조회 API",
            description = "suggestionId로 제안 상세(상세 분석·팁 등)를 조회합니다. 본인 채널의 제안만 조회 가능하며, "
                    + "존재하지 않으면 404, 본인 제안이 아니면 403을 반환합니다.")
    @GetMapping("/suggestions/{suggestionId}")
    ApiResponse<SuggestionDetail> getSuggestionDetail(
            @Parameter(description = "조회할 제안 아이디", example = "1")
            @PathVariable("suggestionId") Long suggestionId,
            @Parameter(hidden = true) @LoginMember Member member);
}
