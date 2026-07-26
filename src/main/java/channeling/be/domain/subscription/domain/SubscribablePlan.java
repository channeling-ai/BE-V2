package channeling.be.domain.subscription.domain;

import channeling.be.domain.member.domain.SubscriptionPlan;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 구독 요청(가입/변경/미리보기)에서 받을 수 있는 '구매 가능한' 플랜만 담은 입력 전용 enum.
 * FREE(무료)·ADMIN(내부 등급)은 여기 없으므로, 요청에 넣으면 enum 바인딩 단계에서 400 으로 거부된다.
 * (권한 상승·비정상 상태 방지)
 */
@Getter
@RequiredArgsConstructor
public enum SubscribablePlan {
    BASIC(SubscriptionPlan.BASIC),
    ENTERPRISE(SubscriptionPlan.ENTERPRISE);

    private final SubscriptionPlan plan;

    /** 실제 등급(SubscriptionPlan)으로 변환 */
    public SubscriptionPlan toPlan() {
        return plan;
    }
}
