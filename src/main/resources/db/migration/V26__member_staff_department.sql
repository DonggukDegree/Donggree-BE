-- 교직원이 온보딩에서 직접 적는 담당 학과. 관리자가 승인할 때 누구인지 식별하는 용도로만 쓴다.
-- 이 컬럼이 생기기 전에 가입한 교직원과 교직원이 아닌 회원은 null이다.
ALTER TABLE public.member ADD COLUMN staff_department character varying(100);
