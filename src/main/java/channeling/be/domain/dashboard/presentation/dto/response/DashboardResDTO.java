package channeling.be.domain.dashboard.presentation.dto.response;

import channeling.be.domain.dashboard.domain.PeriodType;
import channeling.be.domain.dashboard.domain.ScoreType;
import channeling.be.domain.dashboard.domain.SuggestionTypeResponse;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 대시보드 응답 DTO 모음.
 */
public class DashboardResDTO {

    private DashboardResDTO() {
    }

    /** GET /dashboards/metadata 응답 */
    public record ChannelMetadata(
            LocalDateTime baseDate,
            ChannelInfo channelInfo,
            List<ChannelScore> channelScoreList
    ) {

        public record ChannelInfo(
                String channelName,
                String profileImageUrl,
                Long subscriberCount,
                Integer subscriberChange
        ) {
        }

        public record ChannelScore(
                ScoreType scoreType,
                Integer score,
                String grade,
                Integer scoreChange
        ) {
        }
    }

    /** GET /dashboards/graph 응답 (6개 스코어 전체) */
    public record ChannelGraphList(
            PeriodType period,
            List<ScoreGraph> scoreGraphs
    ) {

        public record ScoreGraph(
                ScoreType scoreType,
                Integer currentScore,
                List<ScorePoint> scoreHistory
        ) {

            public record ScorePoint(
                    LocalDate date,
                    Integer score
            ) {
            }
        }
    }

    /** GET /dashboards/suggestions 응답 */
    public record SuggestionList(
            String summaryMessage,
            List<SuggestionCard> suggestionList
    ) {

        public record SuggestionCard(
                Long suggestionId,
                SuggestionTypeResponse suggestionType,
                String title,
                String description
        ) {
        }
    }

    /** GET /dashboards/suggestions/{suggestionId} 응답 */
    public record SuggestionDetail(
            Long suggestionId,
            SuggestionTypeResponse suggestionType,
            String title,
            String description,
            JsonNode expectedMetrics,
            String detailAnalysis,
            JsonNode tips
    ) {
    }
}
