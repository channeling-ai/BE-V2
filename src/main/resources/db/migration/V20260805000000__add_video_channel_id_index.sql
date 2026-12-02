-- 채널 리포트 목록 쿼리 최적화용 인덱스
--   대상: SELECT ... FROM report r JOIN video v ON r.video_id=v.id
--         WHERE v.channel_id=? AND v.video_category (<>|=) 'SHORTS'
--         ORDER BY r.updated_at DESC
--
-- 근거(실측, 100만 행): video.channel_id 인덱스 부재 시 video Parallel Seq Scan
--   → EXPLAIN ANALYZE 50.185ms, 인덱스 적용 후 0.472ms (≈106×).
--   raw: load/results/03-index-explain-1M.md
--
-- channel_id 단일. video_category는 (channel_id, video_category) 복합으로도 검토했으나 제외:
--   - `<> SHORTS` 경로는 <> 가 비-sargable라 category를 인덱스로 못 씀(Filter만).
--   - `= SHORTS` 경로 이득도 채널당 소량 행에서 0.43ms→0.28ms 수준(sub-ms).
--   - 저카디널리티 컬럼이라 후행으로서 변별력이 낮고 인덱스만 넓어짐.
-- report.video_id 조인은 기존 uq_report_video_start_end(video_id, ...)가 이미 커버.
--
-- 참고: 대용량 운영 테이블에 무중단 적용이 필요하면 CREATE INDEX CONCURRENTLY 고려
--       (단 Flyway 트랜잭션 밖 실행 설정 필요).

CREATE INDEX IF NOT EXISTS idx_video_channel_id
    ON video (channel_id);
