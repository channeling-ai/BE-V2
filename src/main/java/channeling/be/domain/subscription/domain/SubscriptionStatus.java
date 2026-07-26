package channeling.be.domain.subscription.domain;

public enum SubscriptionStatus {
    PENDING,          // 생성됨, 첫 결제 전
    ACTIVE,           // 정상 구독 중
    PAST_DUE,         // 결제 실패(재시도 대상)
    CANCEL_SCHEDULED, // 취소 예약 — 재청구 중단, 다음 결제일까지 등급 유지 후 소멸
    CANCELLED         // 해지(소멸 완료)
}
