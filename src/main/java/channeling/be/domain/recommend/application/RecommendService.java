package channeling.be.domain.recommend.application;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.recommend.domain.PoolVideo;

import java.util.List;

public interface RecommendService {

    /**
     * 로그인 회원 채널의 구독자 밴드(0.8~3.0배)에 드는 경쟁(RIVAL) 영상을 조회순으로 조회합니다.
     */
    List<PoolVideo> getRivalVideos(Member member);

    /**
     * 로그인 회원 채널 카테고리의 리더(LEADER) 최신영상을 조회하고, 부족하면 RIVAL 영상으로 채웁니다.
     */
    List<PoolVideo> getLeaderVideos(Member member);
}
