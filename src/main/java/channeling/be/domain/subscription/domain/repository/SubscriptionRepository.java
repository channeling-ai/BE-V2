package channeling.be.domain.subscription.domain.repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import channeling.be.domain.subscription.domain.Subscription;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    /** 멤버당 구독 1개 — 기존 구독 조회(중복 생성 방지용) */
    Optional<Subscription> findByMemberId(Long memberId);

    boolean existsByMemberId(Long memberId);

    /**
     * 정기결제/소멸 대상 일괄 조회 (DB 왕복 1회).
     *  - ACTIVE          : 결제 예정일 도래 → 청구 (YEARLY 는 결제일이 1년 뒤라 자동 제외)
     *  - PAST_DUE        : 재시도 예약 시각 도래 → 재청구
     *  - CANCEL_SCHEDULED: 결제 예정일 도래 → 결제 없이 소멸(FREE 전환)
     * Subscription 은 연관관계(LAZY)가 없어 이 조회만으로 N+1 없이 필요한 필드가 다 로딩된다.
     */
    @Query("""
            select s from Subscription s
            where (s.status = channeling.be.domain.subscription.domain.SubscriptionStatus.ACTIVE
                       and s.nextBillingDate <= :today)
               or (s.status = channeling.be.domain.subscription.domain.SubscriptionStatus.PAST_DUE
                       and s.nextRetryAt <= :now)
               or (s.status = channeling.be.domain.subscription.domain.SubscriptionStatus.CANCEL_SCHEDULED
                       and s.nextBillingDate <= :today)
            """)
    List<Subscription> findAllDueForBilling(@Param("today") LocalDate today, @Param("now") LocalDateTime now);
}
