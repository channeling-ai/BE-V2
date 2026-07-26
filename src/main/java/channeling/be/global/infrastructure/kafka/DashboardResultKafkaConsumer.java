package channeling.be.global.infrastructure.kafka;

import channeling.be.domain.channel.domain.Channel;
import channeling.be.domain.channel.domain.repository.ChannelRepository;
import channeling.be.domain.dashboard.domain.ChannelDashboard;
import channeling.be.domain.dashboard.domain.ChannelSuggestion;
import channeling.be.domain.dashboard.domain.repository.ChannelDashboardRepository;
import channeling.be.domain.dashboard.domain.repository.ChannelSuggestionRepository;
import channeling.be.global.infrastructure.kafka.dto.consumer.DashboardResultMessage;
import channeling.be.global.infrastructure.kafka.dto.consumer.DashboardScoresPayload;
import channeling.be.global.infrastructure.kafka.dto.consumer.DashboardSuggestionsPayload;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

/**
 * dashboard-result-v3 수신 → step 분기.
 *
 * 한 메시지 = 한 step → consume() 자체가 그 step의 독립 트랜잭션이 된다
 * (scores/suggestions는 별도 메시지로 도착하므로 자연히 분리된다).
 *
 * - step=scores      : 오늘 행 find-or-create + updateScores (raw_metrics 미저장)
 * - step=suggestions : 같은 행의 suggestion 전체 교체 (실패면 테이블 미변경)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DashboardResultKafkaConsumer {

    private static final String STEP_SCORES = "scores";
    private static final String STEP_SUGGESTIONS = "suggestions";

    private final ChannelRepository channelRepository;
    private final ChannelDashboardRepository dashboardRepository;
    private final ChannelSuggestionRepository suggestionRepository;
    private final ObjectMapper objectMapper;

    @Transactional
    @KafkaListener(
            topics = "${spring.kafka.topic.dashboard-result}",
            groupId = "channeling-be-dashboard-result",
            containerFactory = "dashboardResultListenerContainerFactory"
    )
    public void consume(DashboardResultMessage message) {
        long startMs = System.currentTimeMillis();
        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");
        log.info("📨 [Dashboard] 결과 수신 - step={}, success={}, channelId={}, date={}",
                message.step(), message.success(), message.channelId(), message.dashboardDate());
        log.info("━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━");

        if (message.step() == null) {
            log.warn("[Dashboard] ⚠️ step 누락 - channelId: {}", message.channelId());
            return;
        }

        try {
            switch (message.step()) {
                case STEP_SCORES -> handleScores(message);
                case STEP_SUGGESTIONS -> handleSuggestions(message);
                default -> log.warn("[Dashboard] ⚠️ 알 수 없는 step - {}", message.step());
            }
            log.info("[Dashboard] ✅ 처리 완료 - step={}, channelId={} ({}ms)",
                    message.step(), message.channelId(), System.currentTimeMillis() - startMs);
        } catch (Exception e) {
            log.error("[Dashboard] ❌ 처리 실패 - step={}, channelId={}: {}",
                    message.step(), message.channelId(), e.getMessage());
            throw new RuntimeException("대시보드 결과 처리 실패 - step: " + message.step(), e);
        }
    }

    // ── step=scores ───────────────────────────────────────────────────────
    private void handleScores(DashboardResultMessage message) throws Exception {
        if (!message.success()) {
            log.warn("[Dashboard] scores 실패 응답 - channelId: {}, date: {} (행 미생성)",
                    message.channelId(), message.dashboardDate());
            return;
        }

        Channel channel = channelRepository.findById(message.channelId()).orElse(null);
        if (channel == null) {
            log.error("[Dashboard] 채널을 찾을 수 없음 - channelId: {}", message.channelId());
            return;
        }

        DashboardScoresPayload payload =
                objectMapper.treeToValue(message.result(), DashboardScoresPayload.class);

        // 오늘 행 find-or-create 후 점수 기록 (raw_metrics 미저장)
        LocalDate dashboardDate = LocalDate.parse(message.dashboardDate());
        boolean[] created = {false};
        ChannelDashboard today = dashboardRepository
                .findByChannelIdAndDashboardDate(channel.getId(), dashboardDate)
                .orElseGet(() -> {
                    created[0] = true;
                    return dashboardRepository.save(ChannelDashboard.builder()
                            .channel(channel)
                            .dashboardDate(dashboardDate)
                            .build());
                });
        log.info("[Dashboard] 대상 행 {} - dashboardId: {}, channelId: {}, date: {}",
                created[0] ? "신규 생성" : "기존 갱신", today.getId(), channel.getId(), dashboardDate);

        applyScores(today, payload.scores());
        today.updateSubscriberDelta(payload.subscriberDelta());

        log.info("[Dashboard] scores 저장 완료 - channelId: {}, date: {}, {} subscriberDelta={}",
                channel.getId(), dashboardDate, fmtScores(payload.scores()),
                payload.subscriberDelta() == null ? "N/A" : payload.subscriberDelta());

        upsertGraphPoints(channel.getId(), payload.graphPoints());
    }

    /**
     * 그래프 소급 포인트 upsert (오늘 제외). 존재 여부를 미리 조회할 필요 없이 전부 시도한다 —
     * 행이 없으면 새로 만들고, 있으면 NULL인 컬럼만 채운다(이미 값이 있는 컬럼은 유지).
     * "행은 있지만 점수가 전부 NULL인 빈 행"(예: 예전 raw_metrics 백필의 잔재)도 이 경로로
     * 채워진다 — {@link ChannelDashboardRepository#upsertGraphPointFillMissing} 참고.
     */
    private void upsertGraphPoints(Long channelId, List<DashboardScoresPayload.GraphPoint> graphPoints) {
        if (graphPoints == null || graphPoints.isEmpty()) {
            log.warn("[Dashboard] graphPoints 없음 - channelId: {}", channelId);
            return;
        }
        for (DashboardScoresPayload.GraphPoint point : graphPoints) {
            DashboardScoresPayload.GraphScores s = point.scores();
            dashboardRepository.upsertGraphPointFillMissing(
                    channelId,
                    LocalDate.parse(point.date()),
                    s != null ? s.growth() : null,
                    s != null ? s.algorithm() : null,
                    s != null ? s.retention() : null,
                    s != null ? s.engagement() : null,
                    s != null ? s.inflow() : null,
                    s != null ? s.upload() : null
            );
        }
        log.info("[Dashboard] graphPoints upsert 시도 완료 - channelId: {}, 개수: {}",
                channelId, graphPoints.size());
    }

    /** 점수 요약 로깅: "growth=72(+5) algorithm=N/A ..." */
    private String fmtScores(DashboardScoresPayload.Scores s) {
        if (s == null) return "scores=null";
        return String.join(" ",
                fmtOne("growth", s.growth()), fmtOne("algorithm", s.algorithm()),
                fmtOne("retention", s.retention()), fmtOne("engagement", s.engagement()),
                fmtOne("inflow", s.inflow()), fmtOne("upload", s.upload()));
    }

    private String fmtOne(String name, DashboardScoresPayload.ScoreItem item) {
        if (item == null || item.score() == null) return name + "=N/A";
        String d = item.delta() == null ? "" : "(" + (item.delta() >= 0 ? "+" : "") + item.delta() + ")";
        return name + "=" + item.score() + d;
    }

    private void applyScores(ChannelDashboard dashboard, DashboardScoresPayload.Scores s) {
        if (s == null) {
            log.warn("[Dashboard] scores 본문이 null - dashboardId: {}", dashboard.getId());
            return;
        }
        dashboard.updateScores(
                score(s.growth()), delta(s.growth()),
                score(s.algorithm()), delta(s.algorithm()),
                score(s.retention()), delta(s.retention()),
                score(s.engagement()), delta(s.engagement()),
                score(s.inflow()), delta(s.inflow()),
                score(s.upload()), delta(s.upload())
        );
    }

    private Integer score(DashboardScoresPayload.ScoreItem item) {
        return item != null ? item.score() : null;
    }

    private Integer delta(DashboardScoresPayload.ScoreItem item) {
        return item != null ? item.delta() : null;
    }

    // ── step=suggestions ──────────────────────────────────────────────────
    private void handleSuggestions(DashboardResultMessage message) throws Exception {
        if (!message.success()) {
            // 점수는 그대로 유효 = "부분 완성 대시보드". 다음날 로그인 시 자연 재생성.
            log.warn("[Dashboard] suggestions 실패 응답 - channelId: {}, date: {} (테이블 미변경)",
                    message.channelId(), message.dashboardDate());
            return;
        }

        LocalDate dashboardDate = LocalDate.parse(message.dashboardDate());
        ChannelDashboard dashboard = dashboardRepository
                .findByChannelIdAndDashboardDate(message.channelId(), dashboardDate)
                .orElse(null);
        if (dashboard == null) {
            log.warn("[Dashboard] ⚠️ suggestions 대상 행 없음(scores 미수신?) - channelId: {}, date: {}",
                    message.channelId(), dashboardDate);
            return;
        }

        DashboardSuggestionsPayload payload =
                objectMapper.treeToValue(message.result(), DashboardSuggestionsPayload.class);

        // 기존 suggestion 전체 교체 (upsert)
        suggestionRepository.deleteByDashboardId(dashboard.getId());
        log.info("[Dashboard] 기존 suggestion 삭제 - dashboardId: {}", dashboard.getId());

        List<DashboardSuggestionsPayload.SuggestionItem> items =
                payload.suggestions() != null ? payload.suggestions() : List.of();

        for (DashboardSuggestionsPayload.SuggestionItem item : items) {
            log.info("[Dashboard]   ├─ suggestion 저장 - type={}, title='{}'", item.type(), item.title());
            suggestionRepository.save(ChannelSuggestion.builder()
                    .dashboard(dashboard)
                    .type(item.type())
                    .title(item.title())
                    .summary(item.summary())
                    .projectedMetrics(jsonToString(item.projectedMetrics()))
                    .detailAnalysis(item.detailAnalysis())
                    .tips(jsonToString(item.tips()))
                    .build());
        }

        dashboard.updateSituationSummary(payload.summaryMessage());

        log.info("[Dashboard] suggestions 저장 완료 - channelId: {}, date: {}, 개수: {}, situationSummary: {}",
                message.channelId(), dashboardDate, items.size(),
                payload.summaryMessage() == null ? "N/A" : "있음");
    }

    private String jsonToString(JsonNode node) {
        return (node == null || node.isNull()) ? null : node.toString();
    }
}
