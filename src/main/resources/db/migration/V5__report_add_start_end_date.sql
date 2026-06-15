-- report 테이블: 리포트 분석 기간(start_date / end_date) 컬럼 추가
ALTER TABLE report
    ADD COLUMN IF NOT EXISTS start_date DATE,
    ADD COLUMN IF NOT EXISTS end_date   DATE;
