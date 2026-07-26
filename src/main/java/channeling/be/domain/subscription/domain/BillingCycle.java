package channeling.be.domain.subscription.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 결제 주기. 등급(SubscriptionPlan)과 분리해서 관리한다.
 *  - MONTHLY : 매달 정가 결제
 *  - YEARLY  : 1년치 선불 일시납(할인)
 *
 * 결제 금액 = plan.getPrice() * months * discountRate
 *   예) BASIC 연간 = 9900 * 12 * 0.8 = 95,040원 (1년치 선불 일시납)
 */
@Getter
@RequiredArgsConstructor
public enum BillingCycle {

    MONTHLY(1, 1.0, 30),    // 1개월, 할인 없음
    YEARLY(12, 0.8, 365);   // 12개월치 선불, 20% 할인

    private final int months;         // 한 번 결제로 커버되는 개월 수
    private final double discountRate; // 정가 대비 배율 (1.0 = 정가)
    private final int periodDays;      // 한 주기의 일수 (업그레이드 일할 차액 계산용)

    /** 이 주기의 총 결제 금액(원) — 정가 * 개월수 * 할인율, 원 단위 반올림 */
    public int totalPrice(int monthlyPrice) {
        return (int) Math.round(monthlyPrice * (long) months * discountRate);
    }
}
