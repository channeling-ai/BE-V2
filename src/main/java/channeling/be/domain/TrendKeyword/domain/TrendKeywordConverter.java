package channeling.be.domain.TrendKeyword.domain;

import channeling.be.domain.TrendKeyword.presentation.TrendKeywordResDTO;

import java.util.List;
import java.util.stream.Collectors;

public class TrendKeywordConverter {

    public static TrendKeywordResDTO.TrendKeywordListDTO toChannelKeywordDTO(
            List<TrendKeyword> realTimeKeywords,
            List<TrendKeyword> channelKeywords
    ) {
        return TrendKeywordResDTO.TrendKeywordListDTO.builder()
                .realTimeTrendKeywordList(realTimeKeywords.stream().map(TrendKeywordConverter::toTrendKeywordInfo).collect(Collectors.toList()))
                .channelTrendKeywordInfoList(channelKeywords.stream().map(TrendKeywordConverter::toTrendKeywordInfo).collect(Collectors.toList()))
                .build();
    }

    private static TrendKeywordResDTO.TrendKeywordInfo toTrendKeywordInfo(TrendKeyword trendKeyword) {
        return TrendKeywordResDTO.TrendKeywordInfo.builder()
                .trendKeywordId(trendKeyword.getId())
                .keywordType(trendKeyword.getKeywordType())
                .keyword(trendKeyword.getKeyword())
                .score(trendKeyword.getScore())
                .startedAt(trendKeyword.getStartedAt())
                .createdAt(trendKeyword.getCreatedAt())
                .scoreStatus(resolveScoreStatus(trendKeyword.getScore(), trendKeyword.getPreviousScore()))
                .build();
    }

    private static TrendKeywordResDTO.ScoreStatus resolveScoreStatus(Integer score, Integer previousScore) {
        if (previousScore == null) return TrendKeywordResDTO.ScoreStatus.NONE;
        int diff = score - previousScore;
        if (diff > 0) return TrendKeywordResDTO.ScoreStatus.UP;
        if (diff < 0) return TrendKeywordResDTO.ScoreStatus.DOWN;
        return TrendKeywordResDTO.ScoreStatus.SAME;
    }
}
