package channeling.be.domain.recommend.presentation;

import channeling.be.domain.auth.annotation.LoginMember;
import channeling.be.domain.member.domain.Member;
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

    @Operation(summary = "추천 리포트 생성 요청", description = "추천 영상 클릭 시 리포트 생성 요청. 일반 리포트와 동일하게 식별자(recommendReportId, youtubeVideoId)만 반환하고, 상태·결과는 GET /report로 조회한다. 유저 무관·영상당 1회 생성 후 공유(캐시 HIT이면 LLM 호출 없음).")
    ApiResponse<RecommendReportResDTO.Created> generate(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                        @Parameter(description = "추천 영상 풀 PK") Long poolVideoId);

    @Operation(summary = "추천 리포트 결과 조회", description = "생성 완료(SSE 통지) 후 최종 결과 폴링/조회용. status가 COMPLETED면 요약/댓글/지표/최적화 4종 포함, PENDING이면 결과 필드는 비어 있음.")
    ApiResponse<RecommendReportResDTO.Detail> getReport(@Parameter(hidden = true) @LoginMember Member loginMember,
                                                        @Parameter(description = "추천 영상 풀 PK") Long poolVideoId);
}
