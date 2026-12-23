package com.donggree.commute.internal.application;

import java.time.LocalDateTime;

/** 제보 시각 기준. 한국 시간으로 정한다. */
public interface CommuteClock {
    LocalDateTime now();
}
