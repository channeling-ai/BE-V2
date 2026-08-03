package channeling.be.domain.subscription.application;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;

import channeling.be.domain.idea.domain.repository.IdeaRepository;
import channeling.be.domain.log.repository.IdeaLogRepository;
import channeling.be.domain.log.repository.ReportLogRepository;
import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.report.domain.repository.ReportRepository;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.PaymentStatus;
import channeling.be.domain.subscription.domain.PlanChangePreview;
import channeling.be.domain.subscription.domain.Subscription;
import channeling.be.domain.subscription.domain.SubscriptionStatus;
import channeling.be.domain.subscription.domain.repository.PaymentHistoryRepository;
import channeling.be.domain.subscription.domain.repository.SubscriptionRepository;
import channeling.be.domain.subscription.presentation.SubscriptionReqDto;
import channeling.be.domain.subscription.presentation.SubscriptionResDto;
import channeling.be.global.infrastructure.nicepay.NicepayClient;
import channeling.be.response.code.status.ErrorStatus;
import channeling.be.response.exception.handler.SubscriptionHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 구독 처리(오케스트레이션).
 *  1) 빌키발급 + 결제 (외부 호출 — 트랜잭션 밖)
 *  2) 결제 성공 시 저장은 SubscriptionWriter(@Transactional) 로 위임
 *
 * B방안: 결제는 이미 됐으므로 저장 실패해도 롤백이 아니라 알림(log.error → 디스코드).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionServiceImpl implements SubscriptionService {

    private final NicepayClient nicepayClient;
    private final SubscriptionWriter subscriptionWriter;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentHistoryRepository paymentHistoryRepository;
    private final ReportRepository reportRepository;
    private final ReportLogRepository reportLogRepository;
    private final IdeaRepository ideaRepository;
    private final IdeaLogRepository ideaLogRepository;

    /**
     * 구독하기 = 신규 가입 + 플랜 변경 통합.
     *  - 구독 없음(신규)     → 전체 금액 결제 → 생성
     *  - 업그레이드          → 차액만 결제 → 플랜 즉시 변경
     *  - 다운그레이드/주기변경 → 결제 없이 컬럼만 예약 (+ BID 교체)
     */
    @Override
    public SubscribeResult subscribe(SubscriptionReqDto.SubscribeReq req, Member member) {
        SubscriptionPlan targetPlan = req.planId().toPlan();   // 입력은 BASIC/ENTERPRISE 만 (enum 단계서 검증됨)
        BillingCycle targetCycle = req.billingCycle();
        NicepayClient.CardInfo card = new NicepayClient.CardInfo(
                req.cardNo(), req.expYear(), req.expMonth(), req.idNo(), req.cardPw());

        Long memberId = member.getId();

        // 빌키발급 (외부, tx 밖) — 신규/변경 모두 카드 받아 새 BID
        String orderId = "ord_" + memberId + "_" + UUID.randomUUID();
        String bid = nicepayClient.issueBillkey(orderId, card);

        // 신규/변경 판별은 '구독 행의 존재'로 한다.
        // member.plan 은 캐시된 등급이라 (해지·데이터 초기화 등으로) 구독 행과 어긋날 수 있어 신뢰하지 않는다.
        Subscription existing = subscriptionRepository.findByMemberId(memberId).orElse(null);
        boolean isNewSubscription = (existing == null || existing.getStatus() == SubscriptionStatus.CANCELLED);

        // ── 구독 없음(또는 해지 완료 후 재가입) → 신규 가입: 전체 금액 결제 ──
        if (isNewSubscription) {
            int amount = targetCycle.totalPrice(targetPlan.getPrice());
            return chargeAndCreate(memberId, targetPlan, targetCycle, bid, orderId, amount);
        }

        // ── 취소 예약 상태에서 재구독 → 재활성화 (결제 없이 재개, 새 BID, 요청 플랜으로) ──
        if (existing.isCancelScheduled()) {
            subscriptionWriter.reactivate(memberId, targetPlan, targetCycle, bid);
            return SubscribeResult.reactivated(orderId);
        }

        // ── 기존 구독 있음 → 변경 (금액·동작은 서버가 계산) ──
        PlanChangePreview preview = existing.previewChange(targetPlan, targetCycle);
        switch (preview.type()) {
            case UPGRADE -> {
                // 업그레이드: 차액만 결제 → 플랜 즉시 변경
                return chargeAndUpgrade(memberId, targetPlan, bid, orderId, preview.immediateCharge());
            }
            case DOWNGRADE, CYCLE_CHANGE -> {
                // 다운그레이드/주기변경: 결제 없이 컬럼만 예약 (+ BID 교체)
                subscriptionWriter.reservePendingChange(memberId, targetPlan, targetCycle, bid);
                return SubscribeResult.reserved(orderId);
            }
            default -> {
                return SubscribeResult.noChange(orderId);
            }
        }
    }

    /** 신규 가입: 전체 금액 결제 → 구독 생성 */
    private SubscribeResult chargeAndCreate(Long memberId, SubscriptionPlan plan, BillingCycle cycle,
                                            String bid, String orderId, int amount) {
        String payOrderId = orderId + "-pay";
        NicepayClient.PaymentResult pay = nicepayClient.charge(bid, payOrderId, amount);
        if (!pay.paid()) {
            // 카드 거절 등 결제 실패 — 저장 없이 종료(고객 귀책, 정상 흐름)
            log.warn("[SUBSCRIPTION] 신규 구독 결제 거절 — 저장 없이 종료 (memberId={}, plan={}/{}, amount={}원, 사유={})",
                    memberId, plan, cycle, amount, pay.message());
            return SubscribeResult.paymentFailed(payOrderId, pay.message());
        }
        try {
            subscriptionWriter.saveSuccessfulPayment(memberId, plan, cycle, bid, payOrderId, pay.tid(), amount,
                    pay.receiptUrl());
        } catch (Exception e) {
            // 결제는 승인됐는데 저장 실패 → 돈은 빠져나갔으나 등급 미반영. 롤백 불가, 수동 조치 필요(알림 대상).
            log.error("[SUBSCRIPTION] 결제 승인됐으나 구독 저장 실패 — 수동 조치 필요 "
                            + "(memberId={}, plan={}/{}, amount={}원, tid={}, orderId={})",
                    memberId, plan, cycle, amount, pay.tid(), payOrderId, e);
            return SubscribeResult.saveFailed(payOrderId);
        }
        return SubscribeResult.success(payOrderId, amount, pay.receiptUrl());
    }

    /** 업그레이드: 차액 결제 → 플랜 즉시 변경 */
    private SubscribeResult chargeAndUpgrade(Long memberId, SubscriptionPlan targetPlan,
                                             String bid, String orderId, int amount) {
        String payOrderId = orderId + "-pay";
        NicepayClient.PaymentResult pay = nicepayClient.charge(bid, payOrderId, amount);
        if (!pay.paid()) {
            // 차액 결제 실패 — 플랜 변경 없이 종료(고객 귀책, 정상 흐름)
            log.warn("[SUBSCRIPTION] 업그레이드 차액 결제 거절 — 변경 없이 종료 (memberId={}, targetPlan={}, amount={}원, 사유={})",
                    memberId, targetPlan, amount, pay.message());
            return SubscribeResult.paymentFailed(payOrderId, pay.message());
        }
        try {
            subscriptionWriter.applyUpgrade(memberId, targetPlan, bid, payOrderId, pay.tid(), amount, pay.receiptUrl());
        } catch (Exception e) {
            // 차액은 승인됐는데 저장 실패 → 돈은 빠져나갔으나 플랜 미반영. 수동 조치 필요(알림 대상).
            log.error("[SUBSCRIPTION] 업그레이드 차액 승인됐으나 저장 실패 — 수동 조치 필요 "
                            + "(memberId={}, targetPlan={}, amount={}원, tid={}, orderId={})",
                    memberId, targetPlan, amount, pay.tid(), payOrderId, e);
            return SubscribeResult.saveFailed(payOrderId);
        }
        return SubscribeResult.success(payOrderId, amount, pay.receiptUrl());
    }

    /**
     * 구독 취소(기간 말 해지).
     *  1) 니스페이 빌키 삭제 (외부, tx 밖) — 저장된 카드로 더 이상 청구 불가
     *  2) 취소 예약 저장(@Transactional) — 다음 결제일까지 등급 유지 후 스케줄러가 FREE 전환
     * @return 현재 등급이 유지되는 마지막 날(다음 결제일)
     */
    @Override
    public LocalDate cancel(Member member) {
        Long memberId = member.getId();
        Subscription subscription = subscriptionRepository.findByMemberId(memberId)
                .orElseThrow(() -> new SubscriptionHandler(ErrorStatus._SUBSCRIPTION_NOT_FOUND));

        // 빌키 삭제 (외부, tx 밖) — 이하 subscription 은 위에서 조회
        String bid = subscription.getBid();
        if (bid != null) {
            String orderId = "ord_" + memberId + "_cancel_" + UUID.randomUUID();
            nicepayClient.deleteBillkey(bid, orderId);
        }

        // 취소 예약 (tx) — 재청구 중단, 다음 결제일에 소멸 예약
        subscriptionWriter.scheduleCancellation(memberId);

        return subscription.getNextBillingDate();
    }

    @Override
    public SubscriptionResDto.SubscriptionPageRes getSubscriptionPage(Member member) {
        Long memberId = member.getId();

        // ── 플랜/상태/갱신일/취소가능/청구내역 ──
        Subscription sub = subscriptionRepository.findByMemberId(memberId).orElse(null);
        boolean hasLive = sub != null && sub.getStatus() != SubscriptionStatus.CANCELLED;

        String plan = member.getPlan().name();
        String status = "NONE";
        String billingCycle = null;
        LocalDate nextBillingDate = null;
        boolean canCancel = false;
        List<SubscriptionResDto.SubscriptionPageRes.BillingItem> billingHistory = List.of();

        if (hasLive) {
            plan = sub.getPlan().name();
            status = sub.getStatus().name();               // ACTIVE / CANCEL_SCHEDULED / PAST_DUE
            billingCycle = sub.getBillingCycle().name();
            nextBillingDate = sub.getNextBillingDate();     // ACTIVE=자동갱신일, CANCEL_SCHEDULED=만료일
            canCancel = sub.getStatus() == SubscriptionStatus.ACTIVE
                    || sub.getStatus() == SubscriptionStatus.PAST_DUE;
            billingHistory = paymentHistoryRepository
                    .findTop5BySubscriptionIdAndStatusOrderByCreatedAtDesc(sub.getId(), PaymentStatus.PAID)
                    .stream()
                    .map(p -> new SubscriptionResDto.SubscriptionPageRes.BillingItem(
                            p.getCreatedAt().toLocalDate(), p.getAmount(), p.getReceiptUrl()))
                    .toList();
        }

        // ── 사용량(당월 기준, 실제 생성 제한과 동일한 카운팅) ──
        LocalDateTime startOfMonth = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        int reportUsed = (int) (reportLogRepository.countMonthlyReports(memberId, startOfMonth)
                + reportRepository.countMonthlyReports(memberId, startOfMonth));
        int ideaUsed = (int) (ideaLogRepository.countMonthlyIdeas(memberId, startOfMonth)
                + ideaRepository.countMonthlyIdeas(memberId, startOfMonth));
        SubscriptionResDto.SubscriptionPageRes.Usage usage = new SubscriptionResDto.SubscriptionPageRes.Usage(
                reportUsed, member.getPlan().getReportLimit(),
                ideaUsed, member.getPlan().getIdeaLimit());

        return new SubscriptionResDto.SubscriptionPageRes(
                plan, status, billingCycle, nextBillingDate, canCancel, usage, billingHistory);
    }

    @Override
    public PlanChangePreview previewPlanChange(SubscriptionPlan targetPlan, BillingCycle targetCycle, Long memberId) {
        // subscribe 와 동일하게 '구독 행 존재'로 신규/변경 판별
        Subscription existing = subscriptionRepository.findByMemberId(memberId).orElse(null);
        boolean isNewSubscription = (existing == null || existing.getStatus() == SubscriptionStatus.CANCELLED);

        // 구독 없음(또는 해지 후) → 신규 가입 미리보기(전체 금액), 있으면 변경 미리보기
        return isNewSubscription
                ? PlanChangePreview.forNewSubscription(targetPlan, targetCycle)
                : existing.previewChange(targetPlan, targetCycle);
    }
}
