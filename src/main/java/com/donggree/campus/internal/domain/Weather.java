package com.donggree.campus.internal.domain;

/**
 * 학교 주변의 날씨. 기온은 섭씨 정수다.
 *
 * @param sky  지금 날씨
 * @param rain 지금부터 자정 사이에 처음 오는 비나 눈. 예보가 없으면 null
 * @param maxGust 지금부터 자정 사이의 최대 순간풍속(m/s)
 */
public record Weather(int temperature, int highest, int lowest, Sky sky, Rain rain, int maxGust) {

    /** @param startHour 시작하는 시(0~23). 이미 오고 있으면 받은 때의 시 */
    public record Rain(int startHour, boolean snow) {}

    public enum Sky {
        CLEAR,
        CLOUDY,
        FOG,
        RAIN,
        SNOW,
        THUNDER;

        /** 세계기상기구 날씨 코드(WMO 4677)를 묶는다. */
        public static Sky fromWmoCode(int code) {
            if (code <= 1) return CLEAR;
            if (code <= 3) return CLOUDY;
            if (code <= 48) return FOG;
            if (code >= 95) return THUNDER;
            if (code >= 71 && code <= 77 || code == 85 || code == 86) return SNOW;
            return RAIN;
        }
    }
}
