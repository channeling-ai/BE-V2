package channeling.be.domain.dashboard.domain.repository;

import channeling.be.domain.dashboard.domain.ChannelDashboard;
import channeling.be.domain.member.domain.Member;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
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
}
