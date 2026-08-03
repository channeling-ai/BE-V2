package channeling.be.domain.subscription.presentation;

import java.time.LocalDate;
import java.util.List;

import channeling.be.domain.subscription.application.SubscribeResult;
import channeling.be.domain.subscription.domain.PlanChangePreview;
import io.swagger.v3.oas.annotations.media.Schema;

public class SubscriptionResDto {

    @Schema(description = "구독 응답")
    public record SubscribeRes(
            @Schema(description = "처리 결과 (SUCCESS/RESERVED/REACTIVATED/PAYMENT_FAILED/SAVE_FAILED/NO_CHANGE)")
            String status,
            @Schema(description = "결제 orderId")
            String orderId,
            @Schema(description = "결제 금액")
            Integer amount,
            @Schema(description = "영수증 URL")
            String receiptUrl,
            @Schema(description = "메시지")
            String message
    ) {
        public static SubscribeRes from(SubscribeResult r) {
            return new SubscribeRes(r.status().name(), r.orderId(), r.amount(), r.receiptUrl(), r.message());
        }
    }

    @Schema(description = "플랜 변경 미리보기 (문구는 프론트가 숫자로 조립)")
    public record PlanChangeRes(
            @Schema(description = "변경 유형 (NEW=신규가입/UPGRADE/DOWNGRADE/CYCLE_CHANGE/SAME)")
            String type,
            @Schema(description = "현재 플랜")
            String currentPlan,
            @Schema(description = "현재 주기")
            String currentCycle,
            @Schema(description = "변경할 플랜")
            String targetPlan,
            @Schema(description = "변경할 주기")
            String targetCycle,
            @Schema(description = "즉시 결제 차액(원). 업그레이드만 > 0")
            Integer immediateCharge,
            @Schema(description = "다음 결제일부터 청구액(원)")
            Integer nextAmount,
            @Schema(description = "변경 요금제가 적용/청구되는 날")
            LocalDate nextBillingDate,
            @Schema(description = "다음 결제일까지 남은 일수")
            Integer remainingDays
    ) {
        public static PlanChangeRes from(PlanChangePreview p) {
            return new PlanChangeRes(p.type().name(), p.currentPlan(), p.currentCycle(),
                    p.targetPlan(), p.targetCycle(), p.immediateCharge(), p.nextAmount(),
                    p.nextBillingDate(), p.remainingDays());
        }
    }

    @Schema(description = "구독 관리 페이지 조회 응답")
    public record SubscriptionPageRes(
            @Schema(description = "현재 플랜 (FREE/BASIC/ENTERPRISE). 화면 표기: BASIC=PRO", example = "BASIC")
            String plan,
            @Schema(description = "구독 상태 (ACTIVE=구독중 / CANCEL_SCHEDULED=해지예약 / PAST_DUE=결제실패재시도 / NONE=무료)", example = "ACTIVE")
            String status,
            @Schema(description = "결제 주기 (MONTHLY/YEARLY). 무료면 null", example = "MONTHLY")
            String billingCycle,
            @Schema(description = "ACTIVE=자동 갱신일 / CANCEL_SCHEDULED=만료일 / 무료면 null", example = "2026-08-27")
            LocalDate nextBillingDate,
            @Schema(description = "취소 버튼 활성 여부 (ACTIVE·PAST_DUE만 true)", example = "true")
            boolean canCancel,
            @Schema(description = "사용량 (당월 기준)")
            Usage usage,
            @Schema(description = "청구 내역 (최신 5건, 결제 성공분)")
            List<BillingItem> billingHistory
    ) {
        @Schema(description = "사용량")
        public record Usage(
                @Schema(description = "리포트 생성 사용량") int reportUsed,
                @Schema(description = "리포트 생성 한도") int reportLimit,
                @Schema(description = "아이디어 생성 사용량") int ideaUsed,
                @Schema(description = "아이디어 생성 한도") int ideaLimit
        ) {
        }

        @Schema(description = "청구 내역 한 건")
        public record BillingItem(
                @Schema(description = "결제일", example = "2026-07-27") LocalDate date,
                @Schema(description = "결제 금액(원)", example = "9900") int amount,
                @Schema(description = "영수증(매출전표) URL. 새 탭/팝업으로 열면 됨. null 이면 '영수증 보기' 미노출",
                        example = "https://npg.nicepay.co.kr/issue/IssueLoader.do?type=0&innerWin=Y&TID=UT0034784m0116")
                String receiptUrl
        ) {
        }
    }

    @Schema(description = "구독 취소 응답")
    public record CancelRes(
            @Schema(description = "현재 등급이 유지되는 마지막 날(다음 결제일). 이 날 이후 FREE 로 전환됨")
            LocalDate accessUntil
    ) {
        public static CancelRes of(LocalDate accessUntil) {
            return new CancelRes(accessUntil);
        }
    }

}
