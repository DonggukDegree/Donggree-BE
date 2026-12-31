-- 회원당 2027년 계획 한 장. 탈퇴 이벤트에서 삭제한다.
CREATE TABLE public.mandalart_2027 (
    member_id bigint PRIMARY KEY,
    version bigint NOT NULL,
    plan jsonb NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    updated_at timestamp(6) without time zone NOT NULL,
    CONSTRAINT mandalart_2027_shape CHECK (
        jsonb_typeof(plan) = 'object' AND plan ?& ARRAY['goals','done','theme','font']
        AND jsonb_typeof(plan->'goals') = 'array' AND jsonb_array_length(plan->'goals') = 8
        AND jsonb_typeof(plan->'done') = 'array' AND jsonb_array_length(plan->'done') = 64
    )
);
