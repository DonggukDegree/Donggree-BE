package com.donggree.campus.internal.application;

import com.donggree.campus.internal.domain.Weather;

/** 학교 주변 날씨 조회. 실패하면 예외를 던진다. */
public interface WeatherClient {
    Weather fetch();
}
