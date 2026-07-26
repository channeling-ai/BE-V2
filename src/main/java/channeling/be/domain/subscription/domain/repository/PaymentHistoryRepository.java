package channeling.be.domain.subscription.domain.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import channeling.be.domain.subscription.domain.PaymentHistory;
import channeling.be.domain.subscription.domain.PaymentStatus;

public interface PaymentHistoryRepository extends JpaRepository<PaymentHistory, Long> {

    /** 멱등키(order_id)로 조회 — 중복 결제 방지 */
    Optional<PaymentHistory> findByOrderId(String orderId);

    /** 청구 내역(화면용): 특정 구독의 최신 결제 5건 (상태 필터) */
    List<PaymentHistory> findTop5BySubscriptionIdAndStatusOrderByCreatedAtDesc(Long subscriptionId, PaymentStatus status);
}
