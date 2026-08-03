package channeling.be.domain.subscription.application;

import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.member.domain.repository.MemberRepository;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.PaymentHistory;
import channeling.be.domain.subscription.domain.Subscription;
import channeling.be.domain.subscription.domain.repository.PaymentHistoryRepository;
import channeling.be.domain.subscription.domain.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 구독 결제 성공 시 DB 저장 (트랜잭션 단위).
 *
 * 외부 결제 호출은 오케스트레이션(SubscriptionServiceImpl)에서 끝내고,
 * 저장만 이 별도 빈의 @Transactional 메서드로 처리한다.
 * (같은 클래스 자기 호출이면 @Transactional 이 안 먹으므로 빈을 분리)
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SubscriptionWriter {

    private final SubscriptionRepository subscriptionRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final MemberRepository memberRepository;

    /** 구독 저장(멤버당 1개 갱신/신규) + 결제이력 + 멤버 등급 변경 */
    @Transactional
    public void saveSuccessfulPayment(Long memberId, SubscriptionPlan plan, BillingCycle cycle,
                                      String bid, String orderId, String tid, int amount, String receiptUrl) {

        LocalDate today = LocalDate.now();
        LocalDate nextBillingDate = today.plusMonths(cycle.getMonths());

        // 멤버당 1개 — 있으면 갱신, 없으면 신규
        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .map(existing -> {
                    existing.updateBid(bid);
                    existing.changePlan(plan);
                    existing.changeCycle(cycle);
                    existing.activate(today, nextBillingDate);
                    return existing;
                })
                .orElseGet(() -> subscriptionRepository.save(
                        Subscription.create(memberId, bid, plan, cycle, today, nextBillingDate)));

        paymentHistoryRepository.save(PaymentHistory.paid(subscription.getId(), orderId, tid, amount, receiptUrl));

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalStateException("member not found: " + memberId));
        member.changePlan(plan);

        log.info("[SUBSCRIPTION] 구독 저장 완료 (memberId={}, plan={}/{}, amount={}원, 다음결제일={})",
                memberId, plan, cycle, amount, nextBillingDate);
    }

    /** 업그레이드 확정: 플랜 즉시 변경 + BID 교체 + 결제이력 + 멤버 등급 변경 (다음 결제일은 유지) */
    @Transactional
    public void applyUpgrade(Long memberId, SubscriptionPlan targetPlan,
                            String bid, String orderId, String tid, int amount, String receiptUrl) {

        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .orElseThrow(() -> new IllegalStateException("활성 구독이 없습니다. memberId=" + memberId));

        subscription.changePlan(targetPlan);   // 즉시 변경 (주기는 동일)
        subscription.updateBid(bid);            // 새 카드(BID) 교체

        paymentHistoryRepository.save(PaymentHistory.paid(subscription.getId(), orderId, tid, amount, receiptUrl));

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalStateException("member not found: " + memberId));
        member.changePlan(targetPlan);

        log.info("[SUBSCRIPTION] 업그레이드 저장 완료 (memberId={}, targetPlan={}, 차액={}원)", memberId, targetPlan, amount);
    }

    /** 다운그레이드/주기변경 예약: 결제 없이 pending 에 저장 + BID 교체 (다음 결제일에 적용) */
    @Transactional
    public void reservePendingChange(Long memberId, SubscriptionPlan targetPlan,
                                     BillingCycle targetCycle, String bid) {

        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .orElseThrow(() -> new IllegalStateException("활성 구독이 없습니다. memberId=" + memberId));

        subscription.reserveChange(targetPlan, targetCycle);
        subscription.updateBid(bid);

        log.info("[SUBSCRIPTION] 플랜 변경 예약 완료 — 다음 결제일부터 적용 (memberId={}, 예약={}/{})",
                memberId, targetPlan, targetCycle);
    }

    // ── 정기결제(스케줄러) ────────────────────────────
    /** 정기결제 성공: 예약 변경 반영 + 다음 결제일 갱신 + 결제이력 + 멤버 등급 동기화 */
    @Transactional
    public void applyRecurringSuccess(Long subscriptionId, String orderId, String tid, int amount, String receiptUrl) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalStateException("subscription not found: " + subscriptionId));

        subscription.renewAfterPayment();   // 예약(다운그레이드/주기변경) 반영 + 다음 결제일 + 재시도 초기화

        paymentHistoryRepository.save(PaymentHistory.paid(subscription.getId(), orderId, tid, amount, receiptUrl));

        Member member = memberRepository.findById(subscription.getMemberId())
                .orElseThrow(() -> new IllegalStateException("member not found: " + subscription.getMemberId()));
        member.changePlan(subscription.getPlan());   // 예약 반영 후 확정된 플랜으로 등급 동기화

        log.info("[BILLING] 정기결제 저장 완료 (subId={}, plan={}/{}, amount={}원, 다음결제일={})",
                subscription.getId(), subscription.getPlan(), subscription.getBillingCycle(),
                amount, subscription.getNextBillingDate());
    }

    /** 정기결제 실패: 재시도 예약 or 소진 시 해지(멤버 FREE 강등) + 실패 이력 */
    @Transactional
    public void markRecurringFailure(Long subscriptionId, String orderId, int amount,
                                     int maxRetry, LocalDateTime nextRetryAt) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalStateException("subscription not found: " + subscriptionId));

        subscription.recordFailure(maxRetry, nextRetryAt);
        paymentHistoryRepository.save(PaymentHistory.failed(subscription.getId(), orderId, amount));

        if (subscription.isCancelled()) {
            Member member = memberRepository.findById(subscription.getMemberId())
                    .orElseThrow(() -> new IllegalStateException("member not found: " + subscription.getMemberId()));
            member.changePlan(SubscriptionPlan.FREE);
            log.warn("[BILLING] 결제 재시도 {}회 모두 실패 → 구독 해지 & FREE 강등 (subId={}, memberId={})",
                    maxRetry, subscription.getId(), subscription.getMemberId());
        } else {
            log.warn("[BILLING] 정기결제 실패 → 재시도 예약 (subId={}, 재시도 {}/{}회, 다음시도={})",
                    subscription.getId(), subscription.getRetryCount(), maxRetry, nextRetryAt);
        }
    }

    /** 재활성화: 취소 예약 상태에서 재구독 — 결제 없이 재개(새 BID) + 멤버 등급 동기화 */
    @Transactional
    public void reactivate(Long memberId, SubscriptionPlan plan, BillingCycle cycle, String bid) {
        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .orElseThrow(() -> new IllegalStateException("활성 구독이 없습니다. memberId=" + memberId));

        subscription.reactivate(plan, cycle, bid);

        Member member = memberRepository.findById(memberId)
                .orElseThrow(() -> new IllegalStateException("member not found: " + memberId));
        member.changePlan(plan);

        log.info("[SUBSCRIPTION] 구독 재활성화 완료 — 결제 없이 재개 (memberId={}, plan={}/{})", memberId, plan, cycle);
    }

    // ── 구독 취소(기간 말 해지) ────────────────────────
    /** 취소 예약 저장 (빌키는 서비스에서 이미 삭제) — 재청구 중단, 다음 결제일에 소멸 */
    @Transactional
    public void scheduleCancellation(Long memberId) {
        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .orElseThrow(() -> new IllegalStateException("활성 구독이 없습니다. memberId=" + memberId));

        subscription.scheduleCancellation();

        log.info("[SUBSCRIPTION] 구독 취소 예약 완료 — 재청구 중단, 이용가능 만료일={} (memberId={})",
                subscription.getNextBillingDate(), memberId);
    }

    /** 취소 예약 구독 소멸: CANCELLED 확정 + 멤버 FREE 강등 */
    @Transactional
    public void lapseCancelledSubscription(Long subscriptionId) {
        Subscription subscription = subscriptionRepository.findById(subscriptionId)
                .orElseThrow(() -> new IllegalStateException("subscription not found: " + subscriptionId));

        subscription.lapse();

        Member member = memberRepository.findById(subscription.getMemberId())
                .orElseThrow(() -> new IllegalStateException("member not found: " + subscription.getMemberId()));
        member.changePlan(SubscriptionPlan.FREE);

        log.info("[BILLING] 구독 취소 만료 → FREE 전환 완료 (subId={}, memberId={})",
                subscription.getId(), subscription.getMemberId());
    }
}
