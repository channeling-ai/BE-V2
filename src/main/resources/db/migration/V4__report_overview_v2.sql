-- report 테이블: topic_avg / update_summary 제거, 신규 컬럼 추가
ALTER TABLE report
    DROP COLUMN IF EXISTS view_topic_avg,
    DROP COLUMN IF EXISTS like_topic_avg,
    DROP COLUMN IF EXISTS comment_topic_avg,
    DROP COLUMN IF EXISTS update_summary,
    ADD COLUMN IF NOT EXISTS total_comment_count        BIGINT,
    ADD COLUMN IF NOT EXISTS positive_comment_percent   DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS negative_comment_percent   DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS neutral_comment_percent    DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS advice_comment_percent     DOUBLE PRECISION,
    ADD COLUMN IF NOT EXISTS comment_summary            JSONB,
    ADD COLUMN IF NOT EXISTS overview_summary           JSONB,
    ADD COLUMN IF NOT EXISTS retention_summary          JSONB,
    ADD COLUMN IF NOT EXISTS seo_summary                JSONB;

-- summary 컬럼: TEXT → JSONB
ALTER TABLE report
    ALTER COLUMN summary TYPE JSONB USING summary::jsonb;

-- 기존 pct 컬럼 타입 변환 (ADD가 스킵된 경우 대비)
ALTER TABLE report
    ALTER COLUMN positive_comment_percent TYPE DOUBLE PRECISION USING positive_comment_percent::double precision,
    ALTER COLUMN negative_comment_percent TYPE DOUBLE PRECISION USING negative_comment_percent::double precision,
    ALTER COLUMN neutral_comment_percent  TYPE DOUBLE PRECISION USING neutral_comment_percent::double precision,
    ALTER COLUMN advice_comment_percent   TYPE DOUBLE PRECISION USING advice_comment_percent::double precision;

-- 기존 TEXT 컬럼 → JSONB (ADD가 스킵된 경우 대비)
ALTER TABLE report
    ALTER COLUMN overview_summary  TYPE JSONB USING overview_summary::jsonb,
    ALTER COLUMN retention_summary TYPE JSONB USING retention_summary::jsonb,
    ALTER COLUMN seo_summary       TYPE JSONB USING seo_summary::jsonb;

-- comment 테이블: author, like_count, is_representative 추가
ALTER TABLE comment
    ADD COLUMN IF NOT EXISTS author            VARCHAR(255),
    ADD COLUMN IF NOT EXISTS like_count        BIGINT,
    ADD COLUMN IF NOT EXISTS is_representative BOOLEAN NOT NULL DEFAULT FALSE;
