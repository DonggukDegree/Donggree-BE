package com.donggree.campus.internal.application;

import com.donggree.campus.internal.domain.FineDust;
import java.util.Optional;

/** 학교 주변 미세먼지 조회. 인증키가 없으면 빈 값, 실패하면 예외를 던진다. */
public interface FineDustClient {
    Optional<FineDust> fetch();
}
