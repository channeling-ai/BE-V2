-- 대시보드에 "한 달(28일) 구독자 순증감" 저장용 컬럼 추가.
-- FastAPI가 current 윈도우([today-30, today-3]) gained-lost SUM으로 계산해 발행하고,
-- Spring이 step=scores 수신 시 저장한다. 데이터 부족이면 null.
ALTER TABLE channel_dashboard
    ADD COLUMN subscriber_delta integer;
