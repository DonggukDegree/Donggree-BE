-- 탈퇴 시 이메일을 즉시 비우므로 NOT NULL을 푼다(카카오 회원번호는 1년 뒤 비식별 값으로 바꿔 NOT NULL·unique 유지).
ALTER TABLE public.member ALTER COLUMN email DROP NOT NULL;

-- 이미 탈퇴한 회원도 새 기준에 맞춰 이름·닉네임·이메일·프로필·본인 인증을 비운다.
UPDATE public.member
SET name = NULL, nickname = NULL, email = NULL, profile_url = NULL, identity_verified = false
WHERE deleted_at IS NOT NULL;

-- 탈퇴 회원의 수강 내역을 개인을 알 수 없는 형태로 남겨 통계에 쓴다.
-- 회원·학번·이름·성적표 원문·평점·과목별 성적과 생성 시각·순번은 두지 않는다(탈퇴 시각과 맞춰 누구인지 알아낼 수 없게).
-- 한 사람의 수강 묶음은 무작위 basket_id 하나를 같이 쓴다.
CREATE TABLE public.anonymous_course_record (
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    basket_id uuid NOT NULL,
    department_id bigint,
    admission_year integer,
    course_code character varying(10),
    course_name character varying(100),
    course_type_name character varying(10),
    area_name character varying(30),
    credits integer,
    semester character varying(10) NOT NULL,
    is_retake boolean NOT NULL,
    CONSTRAINT anonymous_course_record_pkey PRIMARY KEY (id)
);
CREATE INDEX idx_anonymous_course_record_basket ON public.anonymous_course_record (basket_id);

-- 이미 탈퇴한 회원마다 가장 최근 성적표(id가 가장 큰 것, 소프트 삭제 여부 무관)의 수강 내역만 묶음 하나로 옮긴다.
-- 회원 순서가 저장 순서에 남지 않도록 무작위 묶음 번호 순으로 넣는다.
WITH latest AS MATERIALIZED (
    SELECT DISTINCT ON (t.member_id) t.id, t.department_id, t.admission_year
    FROM public.transcript t JOIN public.member m ON m.id = t.member_id
    WHERE m.deleted_at IS NOT NULL
    ORDER BY t.member_id, t.id DESC),
baskets AS MATERIALIZED (
    SELECT id, department_id, admission_year, gen_random_uuid() AS basket_id FROM latest)
INSERT INTO public.anonymous_course_record (basket_id, department_id, admission_year, course_code, course_name,
    course_type_name, area_name, credits, semester, is_retake)
SELECT b.basket_id, b.department_id, b.admission_year, c.course_code, c.course_name,
    c.course_type_name, c.area_name, c.credits, c.semester, c.is_retake
FROM baskets b JOIN public.course_record c ON c.transcript_id = b.id
ORDER BY b.basket_id, c.semester;

-- 탈퇴 회원의 성적표를 다시 올려 숨겨진 이전 성적표까지 모두 지운다(수강 이력 먼저).
DELETE FROM public.course_record
WHERE transcript_id IN (
    SELECT t.id FROM public.transcript t JOIN public.member m ON m.id = t.member_id
    WHERE m.deleted_at IS NOT NULL);
DELETE FROM public.transcript t
USING public.member m
WHERE m.id = t.member_id AND m.deleted_at IS NOT NULL;

-- 완료된 모듈 간 이벤트 기록(회원 ID 포함)은 이제 완료 즉시 지운다. 쌓여 있던 완료 기록도 정리한다.
DELETE FROM public.event_publication WHERE completion_date IS NOT NULL;
