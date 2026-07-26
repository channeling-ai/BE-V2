package channeling.be.domain.subscription.application;

import java.time.LocalDate;

import channeling.be.domain.member.domain.Member;
import channeling.be.domain.member.domain.SubscriptionPlan;
import channeling.be.domain.subscription.domain.BillingCycle;
import channeling.be.domain.subscription.domain.PlanChangePreview;
import channeling.be.domain.subscription.presentation.SubscriptionReqDto;
import channeling.be.domain.subscription.presentation.SubscriptionResDto;

public interface SubscriptionService {

    /**
     * 구독하기 = 신규 가입 + 플랜 변경 통합.
     *  - member.plan == FREE (구독 없음) → 신규 가입(전체 결제)
     *  - 업그레이드 → 차액 결제, 다운그레이드/주기변경 → 다음 결제일 예약
     */
    SubscribeResult subscribe(SubscriptionReqDto.SubscribeReq req, Member member);

    /** 구독 취소(기간 말 해지): 빌키 삭제 + 재청구 중단. 반환값 = 등급 유지 마지막 날(다음 결제일) */
    LocalDate cancel(Member member);

    /** 구독 관리 페이지 조회 — 플랜/갱신일/취소가능/사용량/청구내역 한 번에 */
    SubscriptionResDto.SubscriptionPageRes getSubscriptionPage(Member member);

    /** 플랜/주기 변경 미리보기 (실제 결제 없음). 화면 표시용 — 남은일/차액/다음결제일/다음금액 */
    PlanChangePreview previewPlanChange(SubscriptionPlan targetPlan, BillingCycle targetCycle, Long memberId);
}
