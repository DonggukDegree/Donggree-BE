package com.donggree.campus.internal.application;

import java.time.LocalDateTime;

/** 오늘을 정하는 기준. 한국 시간으로 정한다. */
public interface CampusClock {
    LocalDateTime now();
}
