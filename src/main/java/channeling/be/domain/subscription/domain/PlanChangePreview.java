package channeling.be.domain.subscription.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

import channeling.be.domain.member.domain.SubscriptionPlan;

/**
 * 플랜/주기 변경 미리보기 결과 (숫자·날짜만. 문구는 프론트가 조립).
 *
 * 규칙:
 *  - 구독 없음(신규 가입) → 전체 금액 즉시 결제 (immediateCharge = 전체 정가)
 *  - 같은 주기 + 업그레이드(가격↑) → 즉시 차액 결제 (immediateCharge > 0)
 *  - 같은 주기 + 다운그레이드(가격↓) → 다음 결제일부터 (immediateCharge = 0)
 *  - 주기 변경(월↔연) → 다음 결제일부터 (immediateCharge = 0)
 */
public record PlanChangePreview(
        ChangeType type,
        String currentPlan,
        String currentCycle,
        String targetPlan,
        String targetCycle,
        int immediateCharge,       // 즉시 결제 금액(원). 신규=전체정가, 업그레이드=차액
        int nextAmount,            // 다음 결제일부터 청구액(원)
        LocalDate nextBillingDate, // 변경 요금제가 적용/청구되는 날
        int remainingDays          // 다음 결제일까지 남은 일수
) {
    public enum ChangeType {
        NEW,           // 구독 없음 → 신규 가입(전체 금액 즉시 결제)
        UPGRADE,       // 같은 주기 업그레이드 → 즉시 차액
        DOWNGRADE,     // 같은 주기 다운그레이드 → 다음 결제일부터
        CYCLE_CHANGE,  // 주기 변경 → 다음 결제일부터
        SAME           // 변화 없음
    }

    /** 구독이 없는 회원(신규 가입) 미리보기 — 전체 금액을 즉시 결제하고 다음 결제일부터 동일 청구 */
    public static PlanChangePreview forNewSubscription(SubscriptionPlan targetPlan, BillingCycle targetCycle) {
        int total = targetCycle.totalPrice(targetPlan.getPrice());
        LocalDate today = LocalDate.now();
        LocalDate nextBillingDate = today.plusMonths(targetCycle.getMonths());
        int remainingDays = (int) ChronoUnit.DAYS.between(today, nextBillingDate);
        return new PlanChangePreview(ChangeType.NEW,
                SubscriptionPlan.FREE.name(), null,
                targetPlan.name(), targetCycle.name(),
                total, total, nextBillingDate, remainingDays);
    }
}
