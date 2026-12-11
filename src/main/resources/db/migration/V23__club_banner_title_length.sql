-- 배너 제목(이미지 배너는 대체 텍스트) 최대 길이를 30자에서 40자로 늘린다. 길이만 넓혀 기존 값은 그대로다.
ALTER TABLE public.club_banner ALTER COLUMN title TYPE character varying(40);
