package com.donggree.fence.internal.application;

import com.donggree.fence.internal.domain.FencePuzzle;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** 발급한 판. 서버에 저장하지 않고 암호화한 토큰으로 클라이언트가 들고 있다가 힌트·완성 요청에 다시 보낸다. */
public record FenceTicket(UUID puzzleId, Instant issuedAt, FencePuzzle puzzle) {
    /** 하루가 지난 판은 힌트·완성을 받지 않는다. 사용 기록 보관 기간도 이 값을 따른다. */
    public static final Duration VALIDITY = Duration.ofHours(24);

    public boolean expiredAt(Instant now) {
        return issuedAt.plus(VALIDITY).isBefore(now);
    }
}
