package channeling.be.domain.dashboard.presentation.converter;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.dashboard.domain.ChannelDashboard;
import channeling.be.domain.dashboard.domain.ChannelSuggestion;
import channeling.be.domain.dashboard.domain.Grade;
import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.domain.ScoreType;
import channeling.be.domain.dashboard.domain.SuggestionTypeResponse;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList.ScoreGraph;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelGraphList.ScoreGraph.ScorePoint;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata.ChannelInfo;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.ChannelMetadata.ChannelScore;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionDetail;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList;
import channeling.be.domain.dashboard.presentation.dto.response.DashboardResDTO.SuggestionList.SuggestionCard;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

@Slf4j
public class DashboardConverter {

    private DashboardConverter() {
    }

    public static ChannelMetadata toChannelMetadata(ChannelDashboard dashboard) {
        return new ChannelMetadata(
                dashboard.getUpdatedAt(),
                toChannelInfo(dashboard),
                toChannelScoreList(dashboard)
        );
    }

    // subscriberChange = FastAPI가 계산한 한 달(28일) 구독자 순증감. 데이터 부족이면 null 그대로 노출.
    private static ChannelInfo toChannelInfo(ChannelDashboard dashboard) {
        Channel channel = dashboard.getChannel();
        return new ChannelInfo(
                channel.getName(),
                channel.getImage(),
                channel.getSubscribe(),
                dashboard.getSubscriberDelta()
        );
    }

    private static List<ChannelScore> toChannelScoreList(ChannelDashboard d) {
        return List.of(
                toChannelScore(ScoreType.CHANNEL_GROWTH, d.getGrowthScore(), d.getGrowthDelta()),
                toChannelScore(ScoreType.ALGORITHM, d.getAlgorithmScore(), d.getAlgorithmDelta()),
                toChannelScore(ScoreType.VIEW_ENGAGEMENT, d.getRetentionScore(), d.getRetentionDelta()),
                toChannelScore(ScoreType.REACTION_DENSITY, d.getEngagementScore(), d.getEngagementDelta()),
                toChannelScore(ScoreType.INFLOW_ACTIVITY, d.getInflowScore(), d.getInflowDelta()),
                toChannelScore(ScoreType.UPLOAD_CYCLE, d.getUploadScore(), d.getUploadDelta())
        );
    }

    private static ChannelScore toChannelScore(ScoreType type, Integer score, Integer delta) {
        return new ChannelScore(type, score, Grade.labelOf(score), delta);
    }

    /**
     * 기간 내 대시보드 행들을 6개 스코어 전체 그래프 응답으로 변환한다.
     *
     * <p>{@code anchorDate}(현재=최신 dashboardDate)를 기준으로 {@link PeriodType}의 오프셋
     * 지점(WEEK 4개 / MONTH 5개)을 각 {@link ScoreType}마다 샘플링한다. 지점 개수는 데이터
     * 유무와 무관하게 고정이다.
     *
     * <p><b>carry-forward</b>: 지점 날짜에 행이 없거나 해당 type 점수가 null이면, 그 날짜
     * 이전(on-or-before)의 가장 최근 유효 점수로 채운다. 조회 구간 안에 그 날짜 이하의 유효
     * 점수가 하나도 없을 때만 null이다. currentScore는 offset 0(현재) 지점의 값이다.
     */
    public static ChannelGraphList toChannelGraphList(PeriodType period,
                                                      LocalDate anchorDate, List<ChannelDashboard> rows) {
        List<ScoreGraph> scoreGraphs = Arrays.stream(ScoreType.values())
                .map(type -> toScoreGraph(type, period, anchorDate, rows))
                .toList();

        return new ChannelGraphList(period, scoreGraphs);
    }

    private static ScoreGraph toScoreGraph(ScoreType type, PeriodType period,
                                           LocalDate anchorDate, List<ChannelDashboard> rows) {
        List<ScorePoint> scoreHistory = period.getDayOffsets().stream()
                .map(offset -> toScorePoint(rows, type, anchorDate.minusDays(offset)))
                .toList();

        Integer currentScore = scoreHistory.get(scoreHistory.size() - 1).score(); // offset 0 = 현재

        return new ScoreGraph(type, currentScore, scoreHistory);
    }

    /**
     * 지점 하나를 만든다. 해당 날짜에 실제 값이 있으면 그대로, 없으면 직전 유효 점수로 carry-forward.
     * carry-forward된 지점은 실제값이 아닌 <b>임시(대체) 값</b>이므로 WARN 로그를 남긴다.
     */
    private static ScorePoint toScorePoint(List<ChannelDashboard> rows, ScoreType type, LocalDate date) {
        ChannelDashboard source = rows.stream()
                .filter(d -> !d.getDashboardDate().isAfter(date) && d.getScore(type) != null)
                .max(Comparator.comparing(ChannelDashboard::getDashboardDate))
                .orElse(null);

        if (source == null) {
            return new ScorePoint(date, null); // 이전 데이터가 전혀 없음
        }

        Integer score = source.getScore(type);
        if (!source.getDashboardDate().isEqual(date)) {
            log.warn("[DashboardConverter] carry-forward 임시값 사용 - type={}, date={} (실제값 없음) → 대체출처={}, score={}",
                    type, date, source.getDashboardDate(), score);
        }
        return new ScorePoint(date, score);
    }

    /**
     * suggestion 목록을 응답으로 변환한다.
     * summaryMessage는 "현재 채널 상황 정리" 종합 문단 — FastAPI가 카드 생성 직후 별도로 만들어
     * {@link ChannelDashboard#getSituationSummary()}에 저장한 값(SITUATION_SUMMARY_SPEC.md).
     * 생성 실패했으면 null 그대로 노출.
     */
    public static SuggestionList toSuggestionList(ChannelDashboard dashboard, List<ChannelSuggestion> suggestions) {
        List<SuggestionCard> cards = suggestions.stream()
                .map(DashboardConverter::toSuggestionCard)
                .toList();

        return new SuggestionList(dashboard.getSituationSummary(), cards);
    }

    private static SuggestionCard toSuggestionCard(ChannelSuggestion suggestion) {
        return new SuggestionCard(
                suggestion.getId(),
                SuggestionTypeResponse.from(suggestion.getType()),
                suggestion.getTitle(),
                suggestion.getSummary()
        );
    }

    /**
     * suggestion 상세를 응답으로 변환한다.
     * projectedMetrics / tips는 jsonb 문자열로 저장돼 있어 실제 JSON(JsonNode)으로 파싱해 노출한다.
     */
    public static SuggestionDetail toSuggestionDetail(ChannelSuggestion suggestion, ObjectMapper objectMapper) {
        return new SuggestionDetail(
                suggestion.getId(),
                SuggestionTypeResponse.from(suggestion.getType()),
                suggestion.getTitle(),
                suggestion.getSummary(),
                readJson(objectMapper, suggestion.getProjectedMetrics()),
                suggestion.getDetailAnalysis(),
                readJson(objectMapper, suggestion.getTips())
        );
    }

    /** jsonb 원문 문자열을 JsonNode로 파싱. 비었거나 파싱 실패 시 null. */
    private static JsonNode readJson(ObjectMapper objectMapper, String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(raw);
        } catch (Exception e) {
            log.warn("[DashboardConverter] suggestion JSON 파싱 실패 - raw={}", raw, e);
            return null;
        }
    }
}
