package channeling.be.domain.subscription.presentation;

import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.SubscribablePlan;
import io.swagger.v3.oas.annotations.media.Schema;

public class SubscriptionReqDto {

    @Schema(description = "구독 요청 (신버전 key-in, 카드정보 포함). 회원은 로그인 정보로 식별")
    public record SubscribeReq(
            @Schema(description = "플랜 (BASIC/ENTERPRISE 만 허용)", example = "BASIC")
            SubscribablePlan planId,
            @Schema(description = "결제 주기 (MONTHLY/YEARLY)", example = "MONTHLY")
            BillingCycle billingCycle,
            @Schema(description = "카드번호", example = "1234567812345678")
            String cardNo,
            @Schema(description = "유효기간 연 YY", example = "28")
            String expYear,
            @Schema(description = "유효기간 월 MM", example = "12")
            String expMonth,
            @Schema(description = "생년월일 6자리 또는 사업자번호 10자리", example = "800101")
            String idNo,
            @Schema(description = "카드비밀번호 앞 2자리", example = "00")
            String cardPw
    ) {
    }

}
