-- 대표 댓글의 YouTube 작성 시각. AI 서버가 RFC3339(UTC) 문자열로 내려주는 값을 UTC 기준으로 저장한다.
ALTER TABLE comment
    ADD COLUMN IF NOT EXISTS published_at TIMESTAMP;
