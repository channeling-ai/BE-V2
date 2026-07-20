package channeling.be.domain.dashboard.application;

import channeling.be.domain.dashboard.domain.ChannelDashboard;
import channeling.be.domain.dashboard.domain.ChannelSuggestion;
import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.domain.repository.ChannelDashboardRepository;
import channeling.be.domain.dashboard.domain.repository.ChannelSuggestionRepository;
import channeling.be.domain.dashboard.presentation.converter.DashboardConverter;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionDetail;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList;
import channeling.be.domain.member.domain.Member;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.DashboardHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final PageRequest LATEST_ONE = PageRequest.of(0, 1);

    private final ChannelDashboardRepository channelDashboardRepository;
    private final ChannelSuggestionRepository channelSuggestionRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public ChannelMetadata getChannelMetadata(Member member) {
        ChannelDashboard dashboard = channelDashboardRepository
                .findLatestWithChannelByMember(member, LATEST_ONE)
                .stream()
                .findFirst()
                .orElseThrow(() -> new DashboardHandler(ErrorStatus._DASHBOARD_NOT_FOUND));

        return DashboardConverter.toChannelMetadata(dashboard);
    }

    @Override
    @Transactional(readOnly = true)
    public ChannelGraphList getChannelGraph(Member member, PeriodType period) {
        log.info("[DashboardService] 그래프 조회 요청 - memberId: {}, period: {}", member.getId(), period);

        LocalDate end = channelDashboardRepository.findLatestDashboardDate(member)
                .orElseThrow(() -> new DashboardHandler(ErrorStatus._DASHBOARD_NOT_FOUND));
        LocalDate start = end.minusDays(period.getMaxOffset());

        List<ChannelDashboard> rows = channelDashboardRepository.findByMemberInPeriod(member, start, end);

        ChannelGraphList result = DashboardConverter.toChannelGraphList(period, end, rows);

        log.info("[DashboardService] 그래프 조회 완료 - memberId: {}, period: {}, window: [{} ~ {}], rows: {}, scoreGraphs: {}",
                member.getId(), period, start, end, rows.size(), result.scoreGraphs().size());

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public SuggestionList getSuggestions(Member member) {
        ChannelDashboard dashboard = channelDashboardRepository
                .findLatestWithChannelByMember(member, LATEST_ONE)
                .stream()
                .findFirst()
                .orElseThrow(() -> new DashboardHandler(ErrorStatus._DASHBOARD_NOT_FOUND));

        List<ChannelSuggestion> suggestions =
                channelSuggestionRepository.findByDashboardIdOrderByIdAsc(dashboard.getId());

        if (suggestions.isEmpty()) {
            throw new DashboardHandler(ErrorStatus._DASHBOARD_NOT_FOUND);
        }

        log.info("[DashboardService] suggestion 조회 완료 - memberId: {}, dashboardId: {}, count: {}",
                member.getId(), dashboard.getId(), suggestions.size());

        return DashboardConverter.toSuggestionList(dashboard, suggestions);
    }

    @Override
    @Transactional(readOnly = true)
    public SuggestionDetail getSuggestionDetail(Member member, Long suggestionId) {
        ChannelSuggestion suggestion = channelSuggestionRepository.findByIdWithChannelMember(suggestionId)
                .orElseThrow(() -> new DashboardHandler(ErrorStatus._SUGGESTION_NOT_FOUND));

        Long ownerId = suggestion.getDashboard().getChannel().getMember().getId();
        if (!ownerId.equals(member.getId())) {
            throw new DashboardHandler(ErrorStatus._SUGGESTION_NOT_MEMBER);
        }

        log.info("[DashboardService] suggestion 상세 조회 - memberId: {}, suggestionId: {}",
                member.getId(), suggestionId);

        return DashboardConverter.toSuggestionDetail(suggestion, objectMapper);
    }
}
