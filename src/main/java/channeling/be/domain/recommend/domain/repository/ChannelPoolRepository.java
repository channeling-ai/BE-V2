package channeling.be.domain.recommend.domain.repository;

import channeling.be.domain.recommend.domain.ChannelPool;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface ChannelPoolRepository extends JpaRepository<ChannelPool, Long> {
    Optional<ChannelPool> findByYoutubeChannelId(String youtubeChannelId);

    // 쓰기 배치 upsert용: 이번 수집 대상 채널 일괄 조회(아이템당 개별 SELECT 방지)
    List<ChannelPool> findByYoutubeChannelIdIn(List<String> youtubeChannelIds);

    List<ChannelPool> findBySubscriberCountIsNull();

    List<ChannelPool> findByIsLeaderTrue();

    // 고아 정리: 영상이 하나도 남지 않은 비리더 채널 삭제. RIVAL 일일 교체로 영상이 빠진 채널을 걷어낸다.
    @Modifying
    @Query("DELETE FROM ChannelPool c WHERE c.isLeader = false "
        + "AND c.id NOT IN (SELECT v.channelPool.id FROM PoolVideo v)")
    int deleteOrphanNonLeaders();
}
