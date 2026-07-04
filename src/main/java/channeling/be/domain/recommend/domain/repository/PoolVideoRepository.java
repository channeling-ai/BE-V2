package channeling.be.domain.recommend.domain.repository;

import channeling.be.domain.recommend.domain.PoolVideo;
import channeling.be.domain.recommend.domain.RecommendSource;
import channeling.be.domain.video.domain.VideoCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PoolVideoRepository extends JpaRepository<PoolVideo, Long> {
    Optional<PoolVideo> findByYoutubeVideoId(String youtubeVideoId);

    // 밴드 목록 쿼리: 카테고리 일치 + 채널 구독자수 BETWEEN + 조회수 DESC
    List<PoolVideo> findByCategoryAndSourceAndChannelPool_SubscriberCountBetweenOrderByViewCountDesc(
        VideoCategory category,
        RecommendSource source,
        Long minSubscriber,
        Long maxSubscriber,
        Pageable pageable
    );

    // 리더 최신영상 목록: 카테고리 일치 + source=LEADER + 업로드 최신순
    List<PoolVideo> findByCategoryAndSourceOrderByPublishedAtDesc(
        VideoCategory category,
        RecommendSource source,
        Pageable pageable
    );

    // 리더 fallback 채움용: 카테고리 일치 + source=RIVAL, 이미 선택된 채널 제외, 채널 구독자수 DESC
    List<PoolVideo> findByCategoryAndSourceAndChannelPool_IdNotInOrderByChannelPool_SubscriberCountDesc(
        VideoCategory category,
        RecommendSource source,
        List<Long> excludedChannelIds,
        Pageable pageable
    );

    // 카테고리별 RIVAL 풀 매일 완전 교체용 삭제
    void deleteByCategoryAndSource(VideoCategory category, RecommendSource source);
}
