package channeling.be.domain.subscription.application;

/**
 * 구독 처리 결과 (서비스 → 컨트롤러).
 */
public record SubscribeResult(
        Status status,
        String orderId,
        Integer amount,
        String receiptUrl,
        String message
) {
    public enum Status {
        SUCCESS,          // 신규가입/업그레이드: 결제 + 저장 성공
        RESERVED,         // 다운그레이드/주기변경: 결제 없이 다음 결제일 예약
        REACTIVATED,      // 취소 예약 상태에서 재구독: 결제 없이 재개 (새 BID)
        PAYMENT_FAILED,   // 결제 실패 (저장 안 함)
        SAVE_FAILED,      // 결제는 성공했으나 저장 실패 (알림 발송됨)
        NO_CHANGE         // 변경 사항 없음
    }

    public static SubscribeResult success(String orderId, int amount, String receiptUrl) {
        return new SubscribeResult(Status.SUCCESS, orderId, amount, receiptUrl, null);
    }

    public static SubscribeResult reserved(String orderId) {
        return new SubscribeResult(Status.RESERVED, orderId, 0, null, "다음 결제일부터 적용됩니다.");
    }

    public static SubscribeResult reactivated(String orderId) {
        return new SubscribeResult(Status.REACTIVATED, orderId, 0, null,
                "구독이 재개되었습니다. 다음 결제일부터 정상 청구됩니다.");
    }

    public static SubscribeResult paymentFailed(String orderId, String message) {
        return new SubscribeResult(Status.PAYMENT_FAILED, orderId, null, null, message);
    }

    public static SubscribeResult saveFailed(String orderId) {
        return new SubscribeResult(Status.SAVE_FAILED, orderId, null, null,
                "결제는 성공했으나 저장 실패 (알림 발송됨)");
    }

    public static SubscribeResult noChange(String orderId) {
        return new SubscribeResult(Status.NO_CHANGE, orderId, 0, null, "변경 사항이 없습니다.");
    }
}
