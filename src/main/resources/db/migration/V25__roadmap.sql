-- 수강 로드맵. 회원마다 계획 하나를 통째로 저장한다. 회원은 member FK 없이 ID로만 참조하며 탈퇴 시 그 회원의 행을 지운다.
CREATE TABLE public.roadmap (
    member_id bigint NOT NULL,
    plan jsonb NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    CONSTRAINT roadmap_pkey PRIMARY KEY (member_id)
);
