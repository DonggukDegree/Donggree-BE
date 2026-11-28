package com.donggree.fence.internal.application;

import java.time.Instant;
import java.time.LocalDate;

/** 판 발급 시각과 스트릭·적립 날짜(한국 표준시) 조회 포트. 서버 시계 구현은 인프라에서 제공한다. */
public interface FenceClock {
    Instant now();

    LocalDate today();
}
