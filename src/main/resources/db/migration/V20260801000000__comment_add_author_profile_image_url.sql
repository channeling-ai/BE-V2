-- 대표 댓글 작성자 프로필 이미지. AI 서버가 YouTube authorProfileImageUrl을 그대로 내려준다.
ALTER TABLE comment
    ADD COLUMN IF NOT EXISTS author_profile_image_url VARCHAR(500);
