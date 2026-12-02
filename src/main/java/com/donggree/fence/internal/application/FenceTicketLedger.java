package com.donggree.fence.internal.application;

import java.time.Instant;
import java.util.UUID;

/**
 * 판별 힌트 사용 수와 완성 여부를 토큰 유효기간 동안만 기억하는 포트.
 * 예전 토큰을 다시 보내 힌트 제한을 넘기거나 같은 판으로 완성 수를 부풀리는 것을 막는다.
 */
public interface FenceTicketLedger {
    /** 힌트 하나를 쓴다. 이미 max개를 썼으면 -1, 아니면 사용 후 개수. */
    int useHint(UUID puzzleId, int max, Instant expiresAt);

    int hintsUsed(UUID puzzleId);

    boolean completed(UUID puzzleId);

    void markCompleted(UUID puzzleId, Instant expiresAt);
}
