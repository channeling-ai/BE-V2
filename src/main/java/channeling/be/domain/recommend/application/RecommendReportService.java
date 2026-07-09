package channeling.be.domain.recommend.application;

import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.presentation.dto.RecommendReportResDTO;
import channeling.be.domain.report.presentation.ReportResDto;

public interface RecommendReportService {

    /**
     * 추천 영상 클릭 시 리포트를 생성하거나 기존 리포트 식별자를 반환합니다.
     * 재생성 대상 판정과 동시성 제어를 단일 원자 upsert로 처리하고, 선점에 성공한 요청만 Kafka를 발행합니다.
     */
    RecommendReportResDTO.Created generate(Member member, Long poolVideoId);

    ReportResDto.OverviewReport getOverview(Long poolVideoId);

    ReportResDto.AnalysisReport getAnalysis(Long poolVideoId);

    ReportResDto.getCommentsByType getComments(Long poolVideoId, CommentType commentType);
}
