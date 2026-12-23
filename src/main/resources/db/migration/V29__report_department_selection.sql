-- 학생이 고른 졸업 요건 기준 학과. 성적표의 원래 학과(department_id)와 이수구분, 이수영역은 바꾸지 않고 따로 남겨 언제든 되돌린다.
ALTER TABLE public.transcript ADD COLUMN report_department_id bigint;
-- 고른 학과가 심화과정과 일반과정을 나누면 함께 고른 과정(ADVANCED, GENERAL).
ALTER TABLE public.transcript ADD COLUMN report_track character varying(10);
ALTER TABLE public.course_record ADD COLUMN original_course_type_name character varying(10);
ALTER TABLE public.course_record ADD COLUMN original_area_name character varying(30);
-- 성적표가 없는 신입생이 로드맵에서 고른 학과. 성적표가 있으면 쓰지 않는다.
ALTER TABLE public.roadmap ADD COLUMN department_id bigint;
ALTER TABLE public.roadmap ADD COLUMN department_track character varying(10);
