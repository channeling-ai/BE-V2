package channeling.be.domain.recommend.domain.repository;

import channeling.be.domain.recommend.domain.RecommendReport;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface RecommendReportRepository extends JpaRepository<RecommendReport, Long> {
    Optional<RecommendReport> findByYoutubeVideoId(String youtubeVideoId);

    /**
     * 영상 메타(poolVideo, 그 채널)까지 한 번에 가져온다.
     * 체험용 리포트는 트랜잭션 밖에서 응답을 조립하므로 LAZY 프록시를 남기면 안 된다.
     * pool_video_id는 풀 갱신으로 null이 될 수 있어 left join.
     */
    @Query("""
            SELECT r FROM RecommendReport r
            LEFT JOIN FETCH r.poolVideo pv
            LEFT JOIN FETCH pv.channelPool
            WHERE r.youtubeVideoId = :youtubeVideoId
            """)
    Optional<RecommendReport> findWithVideoByYoutubeVideoId(@Param("youtubeVideoId") String youtubeVideoId);

    /**
     * 리포트 생성/재생성을 단일 원자 연산으로 선점한다.
     * - 행 없음 → PENDING insert (선점 성공)
     * - FAILED / stale COMPLETED / stuck PENDING → PENDING으로 전이 (선점 성공)
     * - fresh COMPLETED / 진행 중 PENDING → no-op (선점 실패)
     * 반환값: 영향받은 행 수(1 = 선점 성공 → Kafka 발행, 0 = 선점 실패).
     * 네이티브라 JPA auditing이 동작하지 않으므로 created_at/updated_at을 명시적으로 채운다.
     */
    @Modifying(clearAutomatically = true)
    @Query(value = """
            INSERT INTO recommend_report (youtube_video_id, pool_video_id, status, created_at, updated_at)
            VALUES (:youtubeVideoId, :poolVideoId, 'PENDING', :now, :now)
            ON CONFLICT (youtube_video_id) DO UPDATE
               SET status = 'PENDING',
                   pool_video_id = EXCLUDED.pool_video_id,
                   updated_at = :now
             WHERE recommend_report.status = 'FAILED'
                OR (recommend_report.status = 'COMPLETED' AND recommend_report.generated_at < :staleThreshold)
                OR (recommend_report.status = 'PENDING'   AND recommend_report.updated_at  < :stuckThreshold)
            """, nativeQuery = true)
    int preemptPending(@Param("youtubeVideoId") String youtubeVideoId,
                       @Param("poolVideoId") Long poolVideoId,
                       @Param("now") LocalDateTime now,
                       @Param("staleThreshold") LocalDateTime staleThreshold,
                       @Param("stuckThreshold") LocalDateTime stuckThreshold);
}
