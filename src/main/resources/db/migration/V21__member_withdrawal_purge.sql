-- 탈퇴 시 이메일을 즉시 비우므로 NOT NULL을 푼다(카카오 회원번호는 1년 뒤 비식별 값으로 바꿔 NOT NULL·unique 유지).
ALTER TABLE public.member ALTER COLUMN email DROP NOT NULL;

-- 이미 탈퇴한 회원도 새 기준에 맞춰 이름·닉네임·이메일·프로필·본인 인증을 비운다.
UPDATE public.member
SET name = NULL, nickname = NULL, email = NULL, profile_url = NULL, identity_verified = false
WHERE deleted_at IS NOT NULL;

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
