package channeling.be.domain.dashboard.application;

import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionDetail;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList;
import channeling.be.domain.member.domain.Member;

public interface DashboardService {

    /**
     * 로그인 멤버 채널의 최신 대시보드 기반 메타데이터를 조회한다.
     *
     * @throws channeling.be.response.exception.handler.DashboardHandler 대시보드가 아직 없으면 404
     */
    ChannelMetadata getChannelMetadata(Member member);

    /**
     * 로그인 멤버 채널의 6개 스코어 전체 시계열(그래프)을 조회한다.
     * 기준일(최신 dashboardDate)부터 period 윈도우만큼 역으로 조회.
     *
     * @throws channeling.be.response.exception.handler.DashboardHandler 대시보드가 아직 없으면 404
     */
    ChannelGraphList getChannelGraph(Member member, PeriodType period);

    /**
     * 로그인 멤버 채널의 최신 대시보드 suggestion 목록을 조회한다.
     *
     * @throws channeling.be.response.exception.handler.DashboardHandler 최신 대시보드가 없거나 제안이 없으면 404
     */
    SuggestionList getSuggestions(Member member);

    /**
     * suggestion 상세를 조회한다. 본인 채널의 제안만 조회 가능.
     *
     * @throws channeling.be.response.exception.handler.DashboardHandler 제안이 없으면 404, 본인 것이 아니면 403
     */
    SuggestionDetail getSuggestionDetail(Member member, Long suggestionId);
}
