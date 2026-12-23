-- 등굣길 에스컬레이터 제보. 회원마다 한 곳에 가장 최근 제보 하나만 두고, 3시간이 지나면 지운다. 회원은 member FK 없이 ID로만 참조한다.
CREATE TABLE public.escalator_report (
    member_id bigint NOT NULL,
    escalator character varying(20) NOT NULL,
    is_stopped boolean NOT NULL,
    reported_at timestamp(6) without time zone NOT NULL,
    CONSTRAINT escalator_report_pkey PRIMARY KEY (member_id, escalator)
);

CREATE INDEX idx_escalator_report_reported_at ON public.escalator_report USING btree (reported_at);
