package channeling.be.domain.recommend.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.comment.domain.CommentType;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.presentation.dto.RecommendReportResDTO;
import channeling.be.domain.recommend.presentation.dto.RecommendResDTO;
import channeling.be.domain.report.presentation.ReportResDto;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

import java.util.List;

@Tag(name = "추천 리포트", description = "추천 리포트 관련 API")
public interface RecommendSwagger {

    @Operation(summary = "나랑 비슷한 채널의 인기 영상 목록", description = "내 카테고리에서 구독자 0.8~3배 채널의 인기 영상 5개")
    ApiResponse<List<RecommendResDTO.RivalVideo>> getRivalVideos(@Parameter(hidden = true) @LoginMember Member loginMember);

    @Operation(summary = "우리 분야 대형 채널의 최신 트렌드 목록", description = "내 카테고리 리더(구독자 50만+) 채널의 최신 업로드 영상 5개")
    ApiResponse<List<RecommendResDTO.LeaderVideo>> getLeaderVideos(@Parameter(hidden = true) @LoginMember Member loginMember);

    @Operation(summary = "추천 리포트 생성 요청", description = "추천 영상 클릭 시 리포트 생성 요청. 일반 리포트와 동일하게 식별자(recommendReportId, youtubeVideoId)만 반환하고, 결과는 생성 완료(SSE 통지) 후 개요/분석/댓글 API로 조회한다. 유저 무관·영상당 1회 생성 후 공유(캐시 HIT이면 LLM 호출 없음).")
    ApiResponse<RecommendReportResDTO.Created> generate(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                        @Parameter(description = "추천 영상 풀 PK") Long poolVideoId);

    @Operation(summary = "추천 리포트 개요 조회", description = "일반 리포트 개요와 동일 shape. 추천 리포트가 생성하지 않는 overview_summary는 null. 생성 미완료 시 예외.")
    ApiResponse<ReportResDto.OverviewReport> getReportOverview(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                              @Parameter(description = "추천 영상 풀 PK") Long poolVideoId);

    @Operation(summary = "추천 리포트 분석 조회", description = "일반 리포트 분석과 동일 shape. 추천 리포트가 생성하지 않는 retentionGraph/viewerRetentionAnalysis는 null. 생성 미완료 시 예외.")
    ApiResponse<ReportResDto.AnalysisReport> getReportAnalysis(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                              @Parameter(description = "추천 영상 풀 PK") Long poolVideoId);

    @Operation(summary = "추천 리포트 타입별 대표 댓글 조회", description = "일반 리포트 댓글과 동일 shape. 대표 댓글은 blob에서 파싱하며 테이블에 영속되지 않아 commentId는 null.")
    ApiResponse<ReportResDto.getCommentsByType> getCommentsByType(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                                 @Parameter(description = "추천 영상 풀 PK") Long poolVideoId,
                                                                 @Parameter(description = "댓글 타입") CommentType commentType);
}
