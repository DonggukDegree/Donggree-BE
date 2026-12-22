-- 학번은 PDF 본인 인증을 마친 회원끼리만 겹칠 수 없다. 인증 전에는 본인 학번인지 알 수 없으므로 같은 학번으로 가입해도 막지 않는다.
ALTER TABLE public.member DROP CONSTRAINT ukadou32rjalvngxrw20hj2nsla;
CREATE UNIQUE INDEX uk_member_verified_student_id ON public.member (student_id) WHERE identity_verified;
CREATE INDEX idx_member_student_id ON public.member (student_id);
