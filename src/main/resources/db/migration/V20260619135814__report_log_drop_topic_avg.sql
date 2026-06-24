-- report_log 테이블: topic_avg 컬럼 제거
ALTER TABLE report_log
    DROP COLUMN IF EXISTS view_topic_avg,
    DROP COLUMN IF EXISTS like_topic_avg,
    DROP COLUMN IF EXISTS comment_topic_avg;
