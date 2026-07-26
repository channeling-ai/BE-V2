package channeling.be.domain.subscription.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import channeling.be.domain.common.BaseEntity;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.global.infrastructure.crypto.BidEncryptConverter;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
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
 * 구독. 멤버당 1개(member_id UNIQUE) — 플랜 변경 시 새로 만들지 않고 이 행을 수정한다.
 */
@Entity
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor
public class Subscription extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private Long memberId;             // 멤버당 1개

    @Convert(converter = BidEncryptConverter.class)
    private String bid;                // NicePay 빌키. DB엔 암호화 저장(코드에선 평문)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionPlan plan;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private BillingCycle billingCycle;   // MONTHLY / YEARLY

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private SubscriptionStatus status;

    private LocalDate lastBillingDate;   // 최근 결제일
    private LocalDate nextBillingDate;

    @Enumerated(EnumType.STRING)
    private SubscriptionPlan pendingPlan;    // 변경 예약 플랜 (다음 결제일 적용, nullable)

    @Enumerated(EnumType.STRING)
    private BillingCycle pendingCycle;       // 변경 예약 주기 (다음 결제일 적용, nullable)

    @Column(nullable = false)
    @Builder.Default
    private Integer retryCount = 0;          // 결제 실패 재시도 횟수

    private LocalDateTime nextRetryAt;       // 다음 재시도 시각 (nullable)

    /** 신규 구독 생성 (첫 결제 성공 시). status = ACTIVE */
    public static Subscription create(Long memberId, String bid, SubscriptionPlan plan,
                                      BillingCycle billingCycle, LocalDate lastBillingDate, LocalDate nextBillingDate) {
        return Subscription.builder()
                .memberId(memberId)
                .bid(bid)
                .plan(plan)
                .billingCycle(billingCycle)
                .status(SubscriptionStatus.ACTIVE)
                .lastBillingDate(lastBillingDate)
                .nextBillingDate(nextBillingDate)
                .build();
    }

    // ── 도메인 행위 ──────────────────────────────
    /** 첫 결제/재시도 성공 시: 활성화 + 최근/다음 결제일 세팅 */
    public void activate(LocalDate lastBillingDate, LocalDate nextBillingDate) {
        this.status = SubscriptionStatus.ACTIVE;
        this.lastBillingDate = lastBillingDate;
        this.nextBillingDate = nextBillingDate;
    }

    /**
     * 플랜/주기 변경 미리보기 계산 (실제 변경 없음).
     * 미리보기와 실제 변경 결제 양쪽에서 이 결과를 사용한다.
     */
    public PlanChangePreview previewChange(SubscriptionPlan targetPlan, BillingCycle targetCycle) {
        int remainingDays = (int) Math.max(0, ChronoUnit.DAYS.between(LocalDate.now(), nextBillingDate));
        int nextAmount = targetCycle.totalPrice(targetPlan.getPrice());

        PlanChangePreview.ChangeType type;
        int immediateCharge = 0;

        if (targetCycle != this.billingCycle) {
            // 주기 변경 → 다음 결제일부터
            type = PlanChangePreview.ChangeType.CYCLE_CHANGE;
        } else if (targetPlan.getPrice() > this.plan.getPrice()) {
            // 같은 주기 업그레이드 → 즉시 차액 = (변경 총액 − 현재 총액) × 남은일수 / 주기일수
            type = PlanChangePreview.ChangeType.UPGRADE;
            int currentTotal = this.billingCycle.totalPrice(this.plan.getPrice());
            int targetTotal = targetCycle.totalPrice(targetPlan.getPrice());
            // 남은일수가 주기일수를 넘을 수 있어(예: 31일 달) 비율을 100%로 상한 → 차액 초과 청구 방지
            int prorationDays = Math.min(remainingDays, this.billingCycle.getPeriodDays());
            immediateCharge = (int) Math.round(
                    (targetTotal - currentTotal) * ((double) prorationDays / this.billingCycle.getPeriodDays()));
        } else if (targetPlan.getPrice() < this.plan.getPrice()) {
            // 같은 주기 다운그레이드 → 다음 결제일부터
            type = PlanChangePreview.ChangeType.DOWNGRADE;
        } else {
            type = PlanChangePreview.ChangeType.SAME;
        }

        return new PlanChangePreview(type,
                this.plan.name(), this.billingCycle.name(),
                targetPlan.name(), targetCycle.name(),
                immediateCharge, nextAmount, nextBillingDate, remainingDays);
    }

    /** 결제 실패 */
    public void markPastDue() {
        this.status = SubscriptionStatus.PAST_DUE;
    }

    /** 플랜 변경(새 구독 생성 X, 이 행만 수정) */
    public void changePlan(SubscriptionPlan plan) {
        this.plan = plan;
    }

    /** 결제 주기 변경 */
    public void changeCycle(BillingCycle billingCycle) {
        this.billingCycle = billingCycle;
    }

    /** 변경 예약(다운그레이드/주기변경) — 다음 결제일에 적용되도록 pending 에 저장 */
    public void reserveChange(SubscriptionPlan pendingPlan, BillingCycle pendingCycle) {
        this.pendingPlan = pendingPlan;
        this.pendingCycle = pendingCycle;
    }

    /** 카드(빌키) 교체 */
    public void updateBid(String bid) {
        this.bid = bid;
    }

    // ── 정기결제(스케줄러) ────────────────────────────
    /**
     * 정기결제 성공: 예약된 변경(다운그레이드/주기변경) 반영 + 다음 결제일 갱신 + 재시도 초기화.
     *  - 예약(pending)이 있으면 이번 결제부터 그 플랜/주기로 확정
     *  - 다음 결제일 = "결제 예정일" 기준 + 주기(MONTHLY=1, YEARLY=12개월) → 결제일 고정, 재시도 지연에도 안 밀림
     */
    public void renewAfterPayment() {
        if (pendingPlan != null) {
            this.plan = pendingPlan;
            this.pendingPlan = null;
        }
        if (pendingCycle != null) {
            this.billingCycle = pendingCycle;
            this.pendingCycle = null;
        }
        LocalDate due = this.nextBillingDate;
        this.lastBillingDate = LocalDate.now();
        this.nextBillingDate = due.plusMonths(this.billingCycle.getMonths());
        this.status = SubscriptionStatus.ACTIVE;
        this.retryCount = 0;
        this.nextRetryAt = null;
    }

    /**
     * 정기결제 실패: 재시도 예약 or 소진 시 해지.
     *  - retryCount < maxRetry → PAST_DUE 로 두고 nextRetryAt 예약
     *  - maxRetry 도달        → CANCELLED (호출측에서 멤버 FREE 강등)
     */
    public void recordFailure(int maxRetry, LocalDateTime nextRetryAt) {
        this.retryCount = (this.retryCount == null ? 0 : this.retryCount) + 1;
        if (this.retryCount >= maxRetry) {
            this.status = SubscriptionStatus.CANCELLED;
            this.nextRetryAt = null;
        } else {
            this.status = SubscriptionStatus.PAST_DUE;
            this.nextRetryAt = nextRetryAt;
        }
    }

    public boolean isCancelled() {
        return this.status == SubscriptionStatus.CANCELLED;
    }

    // ── 구독 취소(기간 말 해지) ────────────────────────
    /**
     * 취소 예약: 재청구 중단 + 다음 결제일까지 등급 유지 후 소멸 예약.
     *  - 예약된 변경(pending)은 취소가 우선하므로 비운다.
     *  - 빌키는 니스페이에서 삭제되므로 로컬에서도 제거한다.
     */
    public void scheduleCancellation() {
        this.status = SubscriptionStatus.CANCEL_SCHEDULED;
        this.pendingPlan = null;
        this.pendingCycle = null;
        this.nextRetryAt = null;
        this.bid = null;   // 니스페이에서 삭제됨(더 이상 결제 불가)
    }

    /** 취소 예약 구독 소멸(다음 결제일 도래): 최종 해지 확정 */
    public void lapse() {
        this.status = SubscriptionStatus.CANCELLED;
    }

    public boolean isCancelScheduled() {
        return this.status == SubscriptionStatus.CANCEL_SCHEDULED;
    }

    /**
     * 취소 예약 상태에서 재구독 → 재활성화.
     *  - 새 BID(카드 재입력) + 요청 플랜/주기로 재개, 상태 ACTIVE
     *  - 이미 낸 기간이라 결제 없음, 결제일(nextBillingDate) 유지 → 다음 결제일부터 정상 청구
     */
    public void reactivate(SubscriptionPlan plan, BillingCycle billingCycle, String bid) {
        this.status = SubscriptionStatus.ACTIVE;
        this.plan = plan;
        this.billingCycle = billingCycle;
        this.bid = bid;
        this.pendingPlan = null;
        this.pendingCycle = null;
        this.retryCount = 0;
        this.nextRetryAt = null;
        // lastBillingDate / nextBillingDate 는 유지 (이미 결제한 기간 그대로)
    }
}
