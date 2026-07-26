package channeling.be.domain.subscription.presentation;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.SubscribablePlan;
import channeling.be.response.exception.handler.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

@Tag(name = "구독 API", description = "구독 가입·플랜 변경·취소·조회 관련 API입니다. "
        + "NicePay 정기결제(빌키) 방식이며, 카드 원본은 저장하지 않고 발급받은 빌키(BID)만 암호화하여 보관합니다.")
public interface SubscriptionSwagger {

    @Operation(summary = "구독하기",
            description = "회원 상태에 따라 신규 가입/플랜 변경/재활성화를 통합 처리합니다. "
                    + "카드 정보로 빌키를 발급받아 결제하며, 카드 원본은 저장하지 않습니다.\n"
                    + "구독이 없으면 신규 가입(전체 금액 결제, SUCCESS), 같은 주기 상위 플랜은 업그레이드(차액 결제, SUCCESS), "
                    + "하위 플랜·주기 변경은 다음 결제일부터 적용 예약(RESERVED), 취소 예약 상태에서 재요청 시 재활성화(REACTIVATED), "
                    + "동일 플랜·주기는 변경 없음(NO_CHANGE)으로 처리합니다.\n"
                    + "결제 실패 시 카드 거절은 PAYMENT_FAILED, 결제 후 저장 실패는 SAVE_FAILED 를 반환합니다. "
                    + "planId 는 BASIC·ENTERPRISE 만 허용됩니다.")
    @PostMapping
    ApiResponse<SubscriptionResDto.SubscribeRes> subscribe(
            @RequestBody SubscriptionReqDto.SubscribeReq req,
            @Parameter(hidden = true) Member loginMember);

    @Operation(summary = "구독 취소",
            description = "기간 말 해지 방식입니다. 다음 청구를 중단하고 저장된 빌키를 삭제합니다. "
                    + "현재 결제 주기 종료일(다음 결제일)까지는 기존 등급을 이용할 수 있으며, 이후 자동으로 FREE 로 전환됩니다. "
                    + "응답 accessUntil 은 등급이 유지되는 마지막 날이며, 취소 예약 상태에서 다시 구독하면 결제 없이 재활성화됩니다.")
    @DeleteMapping
    ApiResponse<SubscriptionResDto.CancelRes> cancel(
            @Parameter(hidden = true) Member loginMember);

    @Operation(summary = "구독 관리 페이지 조회",
            description = "구독 관리 화면에 필요한 정보를 한 번에 조회합니다. "
                    + "현재 플랜과 상태(ACTIVE/CANCEL_SCHEDULED/PAST_DUE/NONE), 다음 결제일(ACTIVE는 갱신일, CANCEL_SCHEDULED는 만료일), "
                    + "취소 버튼 활성 여부, 당월 사용량(리포트/아이디어 생성 수와 한도), 결제 성공 내역 최신 5건을 반환합니다.")
    @GetMapping("/me")
    ApiResponse<SubscriptionResDto.SubscriptionPageRes> getSubscriptionPage(
            @Parameter(hidden = true) Member loginMember);

    @Operation(summary = "플랜 변경 미리보기",
            description = "플랜/주기 변경 시 즉시 결제 금액과 다음 청구 정보를 미리 계산합니다. 실제 결제·변경은 하지 않습니다.\n"
                    + "구독이 없으면 신규 가입(NEW, 전체 금액), 같은 주기 상위 플랜은 업그레이드(UPGRADE, 남은 기간 차액), "
                    + "다운그레이드·주기 변경은 즉시 결제 0원으로 다음 결제일부터 적용됩니다. targetPlan 은 BASIC·ENTERPRISE 만 허용됩니다.")
    @GetMapping("/change/preview")
    ApiResponse<SubscriptionResDto.PlanChangeRes> previewPlanChange(
            @Parameter(description = "변경할 플랜 (BASIC/ENTERPRISE)", example = "ENTERPRISE")
            @RequestParam SubscribablePlan targetPlan,
            @Parameter(description = "변경할 결제 주기 (MONTHLY/YEARLY)", example = "MONTHLY")
            @RequestParam BillingCycle targetCycle,
            @Parameter(hidden = true) Member loginMember);
}
