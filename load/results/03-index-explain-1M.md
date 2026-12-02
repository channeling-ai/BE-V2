# 03. 인덱스 최적화 — EXPLAIN ANALYZE 원본 (실측)

> 대상 쿼리: 채널 리포트 목록 `GET /channels/{id}/reports`
> ```sql
> SELECT r.* FROM report r JOIN video v ON r.video_id = v.id
> WHERE v.channel_id = ? AND v.video_category <> 'SHORTS'
> ORDER BY r.updated_at DESC LIMIT 10;
> ```
> 환경: PostgreSQL 17(pgvector/pgvector:pg17, 컨테이너 `postgres_db`), DB=channeling
> 데이터 규모: **report 1,000,003 / video 1,000,019 / channel 10,002 / member 10,002**
> 측정 채널: `channel_id=106621` (비-SHORTS 리포트 84개)
> 측정 방식: `EXPLAIN (ANALYZE, BUFFERS)`, 캐시 워밍 후 2번째 실행 채택
> 일시: 2026-08-05

---

## 요약

| 상태 | 인덱스 | 실행계획 | Execution Time |
|---|---|---|---|
| **before** | video.channel_id 인덱스 **없음** | Parallel Seq Scan(video 100만) + top-N heapsort | **50.185 ms** |
| **after** | `video(channel_id)` 단일 | Bitmap Index Scan → Nested Loop | **0.472 ms** |
| 개선 | | | **≈ 106×** |

- report 쪽 조인은 기존 유니크 인덱스 `uq_report_video_start_end(video_id, start_date, end_date)`가 이미 커버 → **별도 report.video_id 인덱스 불필요**.
- before의 병목은 `video.channel_id` 인덱스 부재로 인한 **video 100만 행 Parallel Seq Scan**(read 19,276 blocks).

---

## RAW ① before (video.channel_id 인덱스 DROP 상태)

```
                                                                          QUERY PLAN
---------------------------------------------------------------------------------------------------------------------------------------------------------------
 Limit  (cost=27146.06..27147.22 rows=10 width=447) (actual time=47.698..50.122 rows=10 loops=1)
   Buffers: shared hit=675 read=19276
   ->  Gather Merge  (cost=27146.06..27154.22 rows=70 width=447) (actual time=47.697..50.118 rows=10 loops=1)
         Workers Planned: 2
         Workers Launched: 2
         Buffers: shared hit=675 read=19276
         ->  Sort  (cost=26146.03..26146.12 rows=35 width=447) (actual time=44.447..44.449 rows=8 loops=3)
               Sort Key: r.updated_at DESC
               Sort Method: top-N heapsort  Memory: 26kB
               Buffers: shared hit=675 read=19276
               Worker 0:  Sort Method: top-N heapsort  Memory: 27kB
               Worker 1:  Sort Method: quicksort  Memory: 26kB
               ->  Nested Loop  (cost=0.42..26145.28 rows=35 width=447) (actual time=1.789..44.374 rows=28 loops=3)
                     Buffers: shared hit=661 read=19276
                     ->  Parallel Seq Scan on video v  (cost=0.00..25849.44 rows=35 width=8) (actual time=1.758..43.946 rows=28 loops=3)
                           Filter: (((video_category)::text <> 'SHORTS'::text) AND (channel_id = 106621))
                           Rows Removed by Filter: 333312
                           Buffers: shared hit=323 read=19276
                     ->  Index Scan using uq_report_video_start_end on report r  (cost=0.42..8.44 rows=1 width=447) (actual time=0.011..0.012 rows=1 loops=84)
                           Index Cond: (video_id = v.id)
                           Buffers: shared hit=338
 Planning:
   Buffers: shared hit=377
 Planning Time: 0.629 ms
 Execution Time: 50.185 ms
(25 rows)
```

## RAW ② after (video.channel_id 인덱스 존재)

```
                                                                     QUERY PLAN
-----------------------------------------------------------------------------------------------------------------------------------------------------
 Limit  (cost=1093.09..1093.12 rows=10 width=447) (actual time=0.416..0.418 rows=10 loops=1)
   Buffers: shared hit=445
   ->  Sort  (cost=1093.09..1093.30 rows=84 width=447) (actual time=0.415..0.416 rows=10 loops=1)
         Sort Key: r.updated_at DESC
         Sort Method: top-N heapsort  Memory: 26kB
         Buffers: shared hit=445
         ->  Nested Loop  (cost=5.62..1091.28 rows=84 width=447) (actual time=0.051..0.352 rows=84 loops=1)
               Buffers: shared hit=442
               ->  Bitmap Heap Scan on video v  (cost=5.20..385.27 rows=84 width=8) (actual time=0.041..0.175 rows=84 loops=1)
                     Recheck Cond: (channel_id = 106621)
                     Filter: ((video_category)::text <> 'SHORTS'::text)
                     Rows Removed by Filter: 16
                     Heap Blocks: exact=100
                     Buffers: shared hit=106
                     ->  Bitmap Index Scan on idx_seed_video_channel  (cost=0.00..5.17 rows=100 width=0) (actual time=0.026..0.027 rows=100 loops=1)
                           Index Cond: (channel_id = 106621)
                           Buffers: shared hit=6
               ->  Index Scan using idx_seed_report_video on report r  (cost=0.42..8.39 rows=1 width=447) (actual time=0.002..0.002 rows=1 loops=84)
                     Index Cond: (video_id = v.id)
                     Buffers: shared hit=336
 Planning:
   Buffers: shared hit=401
 Planning Time: 0.803 ms
 Execution Time: 0.472 ms
(24 rows)
```

## RAW ③ after — 복합 인덱스 `video(channel_id, video_category)`, `<> SHORTS`

동일 성능(0.462ms). `<>`는 비-sargable라 video_category가 **Filter로만** 쓰임(인덱스 조건 아님) → 단독 `channel_id` 인덱스와 실질 동일.

```
 Limit  (actual time=0.415..0.417 rows=10 loops=1)
   ->  Sort (Sort Key: r.updated_at DESC, top-N heapsort 26kB)
         ->  Nested Loop  (actual time=0.041..0.373 rows=84)
               ->  Bitmap Heap Scan on video v  (rows=84)
                     Recheck Cond: (channel_id = 106621)
                     Filter: ((video_category)::text <> 'SHORTS'::text)   -- 인덱스 조건 아님
                     ->  Bitmap Index Scan on idx_video_channel_category (Index Cond: channel_id = 106621)
               ->  Index Scan using uq_report_video_start_end on report r (rows=1 loops=84)
 Execution Time: 0.462 ms
```

## RAW ④ after — 복합 인덱스, `= SHORTS` (등호 경로: 복합이 완전 활용됨)

등호에선 video_category가 **인덱스 조건**으로 들어가 Index Scan(더 좁게). → 복합 인덱스 채택 근거.

```
 Limit  (actual time=0.278..0.279 rows=10 loops=1)
   ->  Sort (Sort Key: r.updated_at DESC, quicksort 27kB)
         ->  Nested Loop  (actual time=0.034..0.253 rows=16)
               ->  Index Scan using idx_video_channel_category on video v  (rows=16)
                     Index Cond: ((channel_id = 106621) AND ((video_category)::text = 'SHORTS'::text))
               ->  Index Scan using uq_report_video_start_end on report r (rows=1 loops=16)
 Execution Time: ~0.28 ms
```

---

## 결론 / 채택 인덱스

- 채택: **`CREATE INDEX idx_video_channel_id ON video (channel_id);`** (단일 컬럼)
  - 106배 개선은 100% `channel_id` 몫 (1M Seq Scan → Bitmap Index Scan).
- **복합 `(channel_id, video_category)`는 검토 후 제외**:
  - `<> SHORTS`: `<>`가 비-sargable → category는 Filter로만 쓰임(위 RAW ③, 이득 0).
  - `= SHORTS`: 복합이면 0.28ms, 단일이면 ~0.43ms — 채널당 소량 행에서 sub-ms 차이(RAW ④ vs 아래 참고).
  - 저카디널리티 후행 컬럼이라 변별력 낮고 인덱스만 넓어짐 + 쓰기 비용↑.
- report.video_id는 기존 `uq_report_video_start_end`로 이미 커버 → 추가 인덱스 없음.
- 마이그레이션: `src/main/resources/db/migration/V20260805000000__add_video_channel_id_index.sql`

### 참고 RAW ⑤ — 단일 `video(channel_id)` 상태에서 `= SHORTS`

복합(RAW ④, 0.28ms Index Scan) 대비 단일은 Bitmap + Filter로 84행 버림, ~0.43ms. 차이 sub-ms.

```
 Nested Loop  (actual time=0.117..0.392 rows=16)
   ->  Bitmap Heap Scan on video v  (rows=16)
         Recheck Cond: (channel_id = 106621)
         Filter: ((video_category)::text = 'SHORTS'::text)
         Rows Removed by Filter: 84
         ->  Bitmap Index Scan on idx_seed_video_channel (Index Cond: channel_id = 106621)
   ->  Index Scan using uq_report_video_start_end on report r (rows=1 loops=16)
 Execution Time: ~0.43 ms
```

## 정직 메모

- **개선 배율은 데이터 볼륨 의존적.** 100만 행 기준 ≈106×이며, 소량(수천 행)에선 옵티마이저가 Seq Scan을 택해 차이가 거의 없음. "1,600×" 같은 단정 수치는 이 환경에서 재현되지 않았음.
- before의 read=19,276은 OS 캐시 상태에 따라 변동 → Execution Time도 캐시 워밍 여부로 요동. 여기 수치는 워밍 후 2회차.
- 인덱스 쓰기 비용(INSERT/UPDATE 오버헤드)은 **미측정**.
