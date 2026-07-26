package channeling.be.domain.subscription.domain;

import channeling.be.domain.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 결제 이력. 결제 시도 1건당 1행. order_id UNIQUE 로 멱등 보장.
 */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class PaymentHistory extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long subscriptionId;

    @Column(nullable = false, unique = true)
    private String orderId;            // 멱등키

    private String tid;                // NicePay 거래 ID

    @Column(nullable = false)
    private Integer amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    public static PaymentHistory paid(Long subscriptionId, String orderId, String tid, int amount) {
        return PaymentHistory.builder()
                .subscriptionId(subscriptionId)
                .orderId(orderId)
                .tid(tid)
                .amount(amount)
                .status(PaymentStatus.PAID)
                .build();
    }

    public static PaymentHistory failed(Long subscriptionId, String orderId, int amount) {
        return PaymentHistory.builder()
                .subscriptionId(subscriptionId)
                .orderId(orderId)
                .amount(amount)
                .status(PaymentStatus.FAILED)
                .build();
    }
}
