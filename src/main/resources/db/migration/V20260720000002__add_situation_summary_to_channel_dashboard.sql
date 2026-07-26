-- "현재 채널 상황 정리" 종합 문단 저장용 컬럼 (SITUATION_SUMMARY_SPEC.md).
-- 조언 카드(channel_suggestion) 생성 직후 별도로 만들어지는 텍스트라, 카드별 다건 테이블이 아니라
-- channel_dashboard(1행=1일=1채널)에 붙인다. 생성 실패해도 null로 두고 카드 발행은 그대로 진행.

ALTER TABLE channel_dashboard
    ADD COLUMN IF NOT EXISTS situation_summary text;
