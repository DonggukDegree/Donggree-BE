-- 학생이 직접 고른 프로필 캐릭터. 고르지 않았으면 null이고 성장 단계의 첫 캐릭터를 보여준다.
-- 성장 단계가 오르면 이전 단계의 선택은 쓰지 않으므로 값을 따로 지우지 않는다.
ALTER TABLE public.member ADD COLUMN profile_character character varying(20);
