-- 관리자 동아리 숨김. 값이 있으면 회원 화면(목록·상세·찜·사이트맵·요청)에서 빠지고, 관리자는 언제든 숨김 해제한다.
-- 정보·사진·모집·찜·요청 내역은 그대로 둔다.
ALTER TABLE public.club ADD COLUMN hidden_at timestamp(6);
