package channeling.be.domain.member.domain.repository;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.MemberStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByGoogleId(String googleId);

    /**
     * 멤버 행에 비관적 쓰기 락(SELECT ... FOR UPDATE)을 걸어 조회.
     * 월 리포트 한도 검증(count → 검증 → 생성)을 멤버 단위로 직렬화하기 위해 사용.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT m FROM Member m WHERE m.id = :id")
    Optional<Member> findByIdForUpdate(@Param("id") Long id);

    /**
     * 특정 상태이고 deletedAt이 특정 시간 이전인 회원 조회 (영구 삭제 대상)
     */
    @Query("SELECT m FROM Member m WHERE m.status = :status AND m.deletedAt < :dateTime")
    List<Member> findAllByStatusAndDeletedAtBefore(
            @Param("status") MemberStatus status,
            @Param("dateTime") LocalDateTime dateTime
    );
}
