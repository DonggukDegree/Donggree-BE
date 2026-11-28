-- 울타리치기 회원 통계와 판 완성 적립 사유. 판은 저장하지 않는다.
-- 동아리 V15~V20보다 먼저 운영에 배포되므로 V14 다음 버전(14.1)으로 둔다.
CREATE TABLE fence_player (
    member_id bigint PRIMARY KEY,
    last_solved_date date,
    current_streak integer NOT NULL DEFAULT 0,
    total_solved integer NOT NULL DEFAULT 0,
    best_seconds_5 integer,
    best_seconds_7 integer,
    best_seconds_10 integer,
    last_puzzle_id uuid,
    CONSTRAINT fence_player_statistics_check CHECK (current_streak >= 0 AND total_solved >= 0
        AND (best_seconds_5 IS NULL OR best_seconds_5 > 0)
        AND (best_seconds_7 IS NULL OR best_seconds_7 > 0)
        AND (best_seconds_10 IS NULL OR best_seconds_10 > 0))
);

-- 기존 회원·사유·대상 유일 인덱스를 재사용한다. FENCE_SOLVED의 대상은 서버 날짜(yyyyMMdd)라 회원당 하루 한 번이다.
ALTER TABLE public.point_history DROP CONSTRAINT point_history_reason_check;
ALTER TABLE public.point_history ADD CONSTRAINT point_history_reason_check CHECK (reason IN (
    'GRADUATION_REPORT_FIRST_VIEW', 'PLACE_REGISTER', 'PLACE_FIRST_REVIEW', 'PLACE_REVIEW',
    'PLACE_INFO_EDIT', 'MYSTERY_SOLVED', 'FENCE_SOLVED'));
