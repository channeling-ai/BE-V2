-- report 테이블: (영상, 분석기간) 단위로 리포트를 하나만 생성하도록 unique 제약 추가
-- 동일 (video_id, start_date, end_date) 중복 생성(동시 요청 포함)을 DB 레벨에서 차단.
-- 참고: start_date/end_date가 NULL인 과거 행은 Postgres 기본 NULLS DISTINCT 규칙상 서로 충돌하지 않음.
ALTER TABLE report
    ADD CONSTRAINT uq_report_video_start_end UNIQUE (video_id, start_date, end_date);
