-- report 테이블: retention_summary → analysis_summary 명칭 통일 (overview/analysis/seo)
ALTER TABLE report
    RENAME COLUMN retention_summary TO analysis_summary;
