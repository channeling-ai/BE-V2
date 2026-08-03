-- 결제 영수증(매출전표) URL 저장
-- NicePay 승인 응답의 receiptUrl(최대 200자)을 그대로 보관한다.
-- 승인 시점에 확정되는 불변값이라 조회 때마다 재조회하지 않는다. 거절 건(FAILED)은 전표가 없어 null.
ALTER TABLE payment_history
    ADD COLUMN IF NOT EXISTS receipt_url varchar(255);
