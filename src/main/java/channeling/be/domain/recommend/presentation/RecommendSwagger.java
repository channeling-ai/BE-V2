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
}
