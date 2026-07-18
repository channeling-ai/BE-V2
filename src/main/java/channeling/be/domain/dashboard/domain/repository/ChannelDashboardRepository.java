package channeling.be.domain.dashboard.domain.repository;

import channeling.be.domain.dashboard.domain.ChannelDashboard;
import channeling.be.domain.member.domain.Member;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface ChannelDashboardRepository extends JpaRepository<ChannelDashboard, Long> {

    Optional<ChannelDashboard> findByChannelIdAndDashboardDate(Long channelId, LocalDate dashboardDate);

    /**
     * 멤버 채널의 최신 대시보드를 channel과 함께 단일 쿼리로 조회 (N+1 방지).
     *
     * <p>channel은 {@code @ManyToOne}(ToOne)이라 {@code Pageable}의 LIMIT이 SQL로 그대로 적용된다
     * (컬렉션 fetch가 아니므로 인메모리 페이징 경고 없음). 최신 1건은
     * {@code PageRequest.of(0, 1)}로 제한하고 호출부에서 {@code findFirst()}로 꺼낸다.
     */
    @Query("""
            select d from ChannelDashboard d
            join fetch d.channel c
            where c.member = :member
            order by d.dashboardDate desc
            """)
    List<ChannelDashboard> findLatestWithChannelByMember(@Param("member") Member member, Pageable pageable);

    /** 멤버 채널 대시보드의 가장 최근 기준일. 행이 없으면 empty. (그래프 윈도우 기준일) */
    @Query("select max(d.dashboardDate) from ChannelDashboard d where d.channel.member = :member")
    Optional<LocalDate> findLatestDashboardDate(@Param("member") Member member);

    /** 멤버 채널의 [start, end] 구간 대시보드를 기준일 오름차순으로 조회 (그래프 시계열). */
    @Query("""
            select d from ChannelDashboard d
            where d.channel.member = :member
              and d.dashboardDate between :start and :end
            order by d.dashboardDate asc
            """)
    List<ChannelDashboard> findByMemberInPeriod(@Param("member") Member member,
                                                @Param("start") LocalDate start,
                                                @Param("end") LocalDate end);

    /**
     * 그래프 소급 포인트 upsert (GRAPH_MULTI_ANCHOR_BACKFILL_PLAN.md).
     *
     * <p>(channel_id, dashboard_date) 유니크 제약(uk_channel_dashboard_channel_date)에 걸리면
     * 컬럼별로 <b>NULL인 것만</b> 채운다 — 이미 유효한 점수가 있는 컬럼은 절대 덮어쓰지 않는다
     * (첫 계산값 고정, 그래프가 로그인마다 흔들리지 않도록). 다만 예전 raw_metrics 백필처럼
     * "행은 있지만 점수가 전부 NULL인 빈 행"이 이미 존재하는 경우, {@code DO NOTHING}이면 영원히
     * 못 채우는 문제가 있어(예: 2026-06-20) {@code DO UPDATE + COALESCE}로 바꿨다. WHERE 절은
     * 6개 컬럼이 전부 채워진 행에 대한 불필요한 쓰기를 건너뛰기 위한 최적화다.
     * delta·subscriberDelta는 그래프 스펙에 없어 항상 null로 둔다(신규 삽입 시에도, 갱신 대상도 아님).
     *
     * <p>JPA {@code save}는 유니크 충돌 시 예외를 던지므로 쓸 수 없어 native upsert를 사용한다.
     */
    @Modifying
    @Query(value = """
            INSERT INTO channel_dashboard
                (channel_id, dashboard_date, growth_score, algorithm_score, retention_score,
                 engagement_score, inflow_score, upload_score, created_at, updated_at)
            VALUES (:channelId, :dashboardDate, :growthScore, :algorithmScore, :retentionScore,
                    :engagementScore, :inflowScore, :uploadScore, now(), now())
            ON CONFLICT (channel_id, dashboard_date) DO UPDATE SET
                growth_score     = COALESCE(channel_dashboard.growth_score, EXCLUDED.growth_score),
                algorithm_score  = COALESCE(channel_dashboard.algorithm_score, EXCLUDED.algorithm_score),
                retention_score  = COALESCE(channel_dashboard.retention_score, EXCLUDED.retention_score),
                engagement_score = COALESCE(channel_dashboard.engagement_score, EXCLUDED.engagement_score),
                inflow_score     = COALESCE(channel_dashboard.inflow_score, EXCLUDED.inflow_score),
                upload_score     = COALESCE(channel_dashboard.upload_score, EXCLUDED.upload_score),
                updated_at       = now()
            WHERE channel_dashboard.growth_score IS NULL
               OR channel_dashboard.algorithm_score IS NULL
               OR channel_dashboard.retention_score IS NULL
               OR channel_dashboard.engagement_score IS NULL
               OR channel_dashboard.inflow_score IS NULL
               OR channel_dashboard.upload_score IS NULL
            """, nativeQuery = true)
    void upsertGraphPointFillMissing(@Param("channelId") Long channelId,
                                     @Param("dashboardDate") LocalDate dashboardDate,
                                     @Param("growthScore") Integer growthScore,
                                     @Param("algorithmScore") Integer algorithmScore,
                                     @Param("retentionScore") Integer retentionScore,
                                     @Param("engagementScore") Integer engagementScore,
                                     @Param("inflowScore") Integer inflowScore,
                                     @Param("uploadScore") Integer uploadScore);
}
