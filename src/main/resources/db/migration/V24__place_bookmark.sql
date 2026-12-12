-- 동글맵 장소 북마크. 회원 본인만 본다. 회원은 member FK 없이 ID로만 참조하며 탈퇴 시 그 회원의 행을 지운다.
CREATE TABLE public.place_bookmark (
    member_id bigint NOT NULL,
    place_id bigint NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    CONSTRAINT place_bookmark_pkey PRIMARY KEY (member_id, place_id),
    CONSTRAINT place_bookmark_place_id_fkey FOREIGN KEY (place_id) REFERENCES public.place (id) ON DELETE CASCADE
);

CREATE INDEX idx_place_bookmark_place_id ON public.place_bookmark USING btree (place_id);
