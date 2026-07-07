-- member에 마지막 로그인 시각 추가 (대시보드 하루 1회 게이트 기준)
-- (원래 dev DB에 적용됐으나 git 미커밋이던 마이그레이션을 실제 스키마 기준으로 복원)
ALTER TABLE member
    ADD COLUMN IF NOT EXISTS last_login_at timestamp(6);
