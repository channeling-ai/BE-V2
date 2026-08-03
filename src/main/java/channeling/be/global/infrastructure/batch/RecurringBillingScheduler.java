package channeling.be.global.infrastructure.batch;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.subscription.application.SubscriptionWriter;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.Subscription;
import channeling.be.domain.subscription.domain.SubscriptionStatus;
import channeling.be.domain.subscription.domain.repository.SubscriptionRepository;
import channeling.be.global.infrastructure.nicepay.NicepayClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 정기결제 스케줄러.
 *  - 매일 결제 예정일(nextBillingDate)이 도래한 활성 구독을 청구한다.
 *  - YEARLY(1년 선불)는 nextBillingDate 가 1년 뒤라 매달 조회에서 자동 제외되고, 그날에만 1회 청구된다.
 *  - 예약된 변경(다운그레이드/주기변경)이 있으면 이번 결제부터 그 플랜/주기로 청구·확정한다.
 *  - 결제 실패는 PAST_DUE 로 두고 재시도, {@link #MAX_RETRY}회 소진 시 해지 + FREE 강등.
 *
 * 결제 오케스트레이션과 동일 원칙: 외부 결제 호출은 트랜잭션 밖, 저장만 SubscriptionWriter(@Transactional).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecurringBillingScheduler {

    private final SubscriptionRepository subscriptionRepository;
    private final SubscriptionWriter subscriptionWriter;
    private final NicepayClient nicepayClient;

    private static final int MAX_RETRY = 3;          // 실패 재시도 최대 횟수
    private static final int RETRY_BACKOFF_DAYS = 1; // 재시도 간격(일)

    /** 개별 처리 결과 — 배치 요약 집계용 */
    private enum Outcome { CHARGED, DECLINED, API_ERROR }

    /** 매일 새벽 4시: 정기결제 + 예약 변경 반영 + 실패 재시도 + 취소 예약 소멸 */
    @Scheduled(cron = "0 0 4 * * ?")
    public void runBilling() {
        LocalDate today = LocalDate.now();
        LocalDateTime now = LocalDateTime.now();

        // 결제 예정일 도래(ACTIVE) + 재시도 시각 도래(PAST_DUE) + 만료 도래(CANCEL_SCHEDULED)를 한 번에 조회
        List<Subscription> targets = subscriptionRepository.findAllDueForBilling(today, now);

        if (targets.isEmpty()) {
            log.info("[BILLING] 정기결제 대상 없음 — 종료");
            return;
        }
        log.info("[BILLING] 정기결제 시작 — 대상 {}건", targets.size());

        int charged = 0, declined = 0, lapsed = 0, apiError = 0, unexpected = 0;
        for (Subscription subscription : targets) {
            try {
                if (subscription.getStatus() == SubscriptionStatus.CANCEL_SCHEDULED) {
                    // 취소 예약 만료: 결제 없이 소멸(FREE 전환) — 상세 로그는 Writer 에서
                    subscriptionWriter.lapseCancelledSubscription(subscription.getId());
                    lapsed++;
                } else {
                    switch (billOne(subscription, now)) {
                        case CHARGED -> charged++;
                        case DECLINED -> declined++;
                        case API_ERROR -> apiError++;
                    }
                }
            } catch (Exception e) {
                // 개별 실패가 전체 배치를 막지 않도록 격리 (빌키발급/DB 등 예기치 못한 예외)
                unexpected++;
                log.error("[BILLING] 정기결제 처리 중 예기치 못한 예외 (subId={}, memberId={})",
                        subscription.getId(), subscription.getMemberId(), e);
            }
        }
        log.info("[BILLING] 정기결제 완료 — 총 {}건 (성공 {}, 거절 {}, 취소소멸 {}, API실패 {}, 예외 {})",
                targets.size(), charged, declined, lapsed, apiError, unexpected);
    }

    private Outcome billOne(Subscription subscription, LocalDateTime now) {
        // 예약된 변경이 있으면 이번 결제부터 그 플랜/주기로 청구 (없으면 현재값)
        SubscriptionPlan effectivePlan = subscription.getPendingPlan() != null
                ? subscription.getPendingPlan() : subscription.getPlan();
        BillingCycle effectiveCycle = subscription.getPendingCycle() != null
                ? subscription.getPendingCycle() : subscription.getBillingCycle();
        int amount = effectiveCycle.totalPrice(effectivePlan.getPrice());   // YEARLY = 정가*12*0.8

        String orderId = "ord_" + subscription.getMemberId() + "_recur_" + UUID.randomUUID();

        // 외부 결제 (트랜잭션 밖)
        NicepayClient.PaymentResult pay;
        try {
            pay = nicepayClient.charge(subscription.getBid(), orderId, amount);
        } catch (Exception e) {
            // API 호출 자체 실패(네트워크/니스페이 장애 등)는 고객 귀책이 아니므로
            // 재시도 횟수를 차감하지 않고, 상태도 그대로 두어 다음 회차에 다시 시도한다. (강등 X)
            log.error("[BILLING] 결제 API 호출 실패 — 재시도 횟수 미차감, 다음 회차 재시도 (subId={}, memberId={})",
                    subscription.getId(), subscription.getMemberId(), e);
            return Outcome.API_ERROR;
        }

        if (pay.paid()) {
            // 상세 로그(저장 완료)는 Writer 에서 남긴다
            subscriptionWriter.applyRecurringSuccess(subscription.getId(), orderId, pay.tid(), amount, pay.receiptUrl());
            return Outcome.CHARGED;
        }
        // 카드 거절/한도초과 등 '실제 결제 실패'만 재시도 횟수 차감 → 소진 시 해지+FREE (상세 로그는 Writer)
        subscriptionWriter.markRecurringFailure(subscription.getId(), orderId, amount,
                MAX_RETRY, now.plusDays(RETRY_BACKOFF_DAYS));
        return Outcome.DECLINED;
    }
}
