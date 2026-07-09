package channeling.be.domain.recommend.presentation.dto;

import channeling.be.domain.recommend.domain.RecommendReport;

public class RecommendReportResDTO {

    // 생성 요청 응답 — 일반 리포트 createReport와 동일하게 식별자만 반환.
    // 실제 결과/상태는 개요/분석/댓글 API로 조회한다.
    public record Created(
            Long recommendReportId,
            String youtubeVideoId
    ) {
        public static Created of(RecommendReport r) {
            return new Created(r.getId(), r.getYoutubeVideoId());
        }
    }
}
