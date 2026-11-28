package com.donggree.mystery.internal.application;

import com.donggree.mystery.internal.domain.MysteryGuestProgress;
import java.util.Optional;

/** 비회원 진행 토큰 암호화 포트. 정답 후보·단서를 숨기고 위·변조된 토큰은 해석하지 않는다. */
public interface MysteryGuestTokens {
    String seal(MysteryGuestProgress progress);

    Optional<MysteryGuestProgress> open(String token);
}
