-- uk_report_video_id(video_id 단독) 제약 제거: 동일 영상의 다른 기간 리포트를 허용
-- 복합 unique (video_id, start_date, end_date)는 V20260627013519에서 이미 추가됨
ALTER TABLE report DROP CONSTRAINT IF EXISTS uk_report_video_id;
