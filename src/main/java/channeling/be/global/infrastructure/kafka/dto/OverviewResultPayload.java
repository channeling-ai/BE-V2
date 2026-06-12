package channeling.be.global.infrastructure.kafka.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Getter
@NoArgsConstructor
@ToString
public class OverviewResultPayload {

    private String summary;

    @JsonProperty("comment_analysis")
    private String commentAnalysis;

    private Long view;

    @JsonProperty("view_topic_avg")
    private Double viewTopicAvg;

    @JsonProperty("view_channel_avg")
    private Double viewChannelAvg;

    @JsonProperty("like_count")
    private Long likeCount;

    @JsonProperty("like_topic_avg")
    private Double likeTopicAvg;

    @JsonProperty("like_channel_avg")
    private Double likeChannelAvg;

    @JsonProperty("comment_count")
    private Long commentCount;

    @JsonProperty("comment_topic_avg")
    private Double commentTopicAvg;

    @JsonProperty("comment_channel_avg")
    private Double commentChannelAvg;

    private Integer concept;

    private Integer seo;

    private Integer revisit;

    @JsonProperty("neutral_comment")
    private Long neutralComment;

    @JsonProperty("advice_comment")
    private Long adviceComment;

    @JsonProperty("positive_comment")
    private Long positiveComment;

    @JsonProperty("negative_comment")
    private Long negativeComment;
}
