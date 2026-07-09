package channeling.be.domain.dashboard.domain.repository;

import channeling.be.domain.dashboard.domain.ChannelSuggestion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ChannelSuggestionRepository extends JpaRepository<ChannelSuggestion, Long> {

    // step=suggestions 수신 시 기존 suggestion 전체 삭제 후 재삽입(교체)에 사용
    void deleteByDashboardId(Long dashboardId);

    // 대시보드의 suggestion 목록 (카드 노출 순서 = id 오름차순)
    List<ChannelSuggestion> findByDashboardIdOrderByIdAsc(Long dashboardId);

    /**
     * 상세 조회용. 소유권 검증을 위해 dashboard → channel → member까지 단일 쿼리로 fetch (N+1 방지).
     */
    @Query("""
            select s from ChannelSuggestion s
            join fetch s.dashboard d
            join fetch d.channel c
            join fetch c.member m
            where s.id = :id
            """)
    Optional<ChannelSuggestion> findByIdWithChannelMember(@Param("id") Long id);
}
