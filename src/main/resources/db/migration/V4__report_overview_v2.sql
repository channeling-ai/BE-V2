-- report 테이블: topic_avg 컬럼 제거, overview_summary / retention_summary / seo_summary 추가
ALTER TABLE report
    DROP COLUMN IF EXISTS view_topic_avg,
    DROP COLUMN IF EXISTS like_topic_avg,
    DROP COLUMN IF EXISTS comment_topic_avg,
    DROP COLUMN IF EXISTS update_summary,
    ADD COLUMN IF NOT EXISTS total_comment_count BIGINT,
    ADD COLUMN IF NOT EXISTS positive_pct        INTEGER,
    ADD COLUMN IF NOT EXISTS negative_pct        INTEGER,
    ADD COLUMN IF NOT EXISTS neutral_pct         INTEGER,
    ADD COLUMN IF NOT EXISTS advice_pct          INTEGER,
    ADD COLUMN IF NOT EXISTS comment_analysis    TEXT,
    ADD COLUMN IF NOT EXISTS overview_summary    TEXT,
    ADD COLUMN IF NOT EXISTS retention_summary   TEXT,
    ADD COLUMN IF NOT EXISTS seo_summary         TEXT;

-- comment 테이블: author, like_count, is_representative 추가
ALTER TABLE comment
    ADD COLUMN IF NOT EXISTS author            VARCHAR(255),
    ADD COLUMN IF NOT EXISTS like_count        BIGINT,
    ADD COLUMN IF NOT EXISTS is_representative BOOLEAN NOT NULL DEFAULT FALSE;
