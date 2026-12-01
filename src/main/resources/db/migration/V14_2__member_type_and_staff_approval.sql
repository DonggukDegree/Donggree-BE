-- 회원 유형(동국대 학생·교직원·외부인)과 교직원 승인. 동아리 V15~보다 먼저 운영에 배포되므로 V14_1 다음 버전(14.2)으로 둔다.
-- 기존 ADMIN 역할은 SUPER_ADMIN으로 이름을 바꾸고, 역할 제약에 교직원(STAFF)·외부인(EXTERNAL)을 더한다.
ALTER TABLE public.member DROP CONSTRAINT member_role_check;
UPDATE public.member SET role = 'SUPER_ADMIN' WHERE role = 'ADMIN';
ALTER TABLE public.member ADD CONSTRAINT member_role_check
    CHECK (role IN ('STUDENT', 'STAFF', 'EXTERNAL', 'SUPER_ADMIN'));

-- 온보딩 완료 시각. 교직원·외부인은 학번이 없으므로 학번 대신 이 값으로 온보딩 완료를 판단한다.
-- 기존 회원은 학번이 있으면 학생으로 온보딩을 마친 것으로 보고 가입 시각으로 채운다(SUPER_ADMIN 포함).
ALTER TABLE public.member ADD COLUMN onboarded_at timestamp(6) without time zone;
UPDATE public.member SET onboarded_at = created_at WHERE student_id IS NOT NULL;

-- 교직원 승인 시각. 관리자가 승인하기 전(null)에는 외부인과 같은 권한이다.
ALTER TABLE public.member ADD COLUMN staff_approved_at timestamp(6) without time zone;
