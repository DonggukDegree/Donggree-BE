package com.donggree.fence.internal.application;

import java.util.Optional;

/** 판 토큰 암호화 포트. 정답을 숨기고 위·변조된 토큰은 해석하지 않는다. */
public interface FenceTicketCodec {
    String encode(FenceTicket ticket);

    Optional<FenceTicket> decode(String token);
}
