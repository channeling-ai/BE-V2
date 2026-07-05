package channeling.be.domain.recommend.presentation;

import channeling.be.domain.recommend.domain.RecommendReport;
import channeling.be.domain.recommend.domain.RecommendReportStatus;
import com.fasterxml.jackson.annotation.JsonRawValue;
import lombok.Builder;

public class RecommendReportResDTO {

    // 생성 요청 응답 — 일반 리포트 createReport와 동일하게 식별자만 반환.
    // 실제 결과/상태는 GET /report(Detail)로 조회한다.
    public record Created(
            Long recommendReportId,
            String youtubeVideoId
    ) {
        public static Created of(RecommendReport r) {
            return new Created(r.getId(), r.getYoutubeVideoId());
        }
    }

    @Builder
    public record Detail(
            Long recommendReportId,
            String youtubeVideoId,
            RecommendReportStatus status,
            // 저장된 JSON 문자열을 그대로 중첩 JSON으로 직렬화 (COMPLETED일 때만 채워짐)
            @JsonRawValue String summary,
            @JsonRawValue String comment,
            @JsonRawValue String metrics,
            @JsonRawValue String optimization
    ) {
        public static Detail from(RecommendReport r) {
            return Detail.builder()
                    .recommendReportId(r.getId())
                    .youtubeVideoId(r.getYoutubeVideoId())
                    .status(r.getStatus())
                    .summary(r.getSummaryJson())
                    .comment(r.getCommentJson())
                    .metrics(r.getMetricsJson())
                    .optimization(r.getOptimizationJson())
                    .build();
        }

        public static Detail pending(RecommendReport r) {
            return Detail.builder()
                    .recommendReportId(r.getId())
                    .youtubeVideoId(r.getYoutubeVideoId())
                    .status(r.getStatus())
                    .build();
        }
    }
}
