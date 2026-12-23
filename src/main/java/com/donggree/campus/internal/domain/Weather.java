package com.donggree.campus.internal.domain;

/**
 * 학교 주변의 오늘 날씨. 기온은 섭씨 정수, 강수 확률은 백분율이다.
 *
 * @param sky 오늘 하루의 대표 날씨
 */
public record Weather(int temperature, int highest, int lowest, int rainChance, Sky sky) {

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
