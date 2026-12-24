package com.donggree.campus.internal.domain;

/**
 * 학교가 있는 중구의 미세먼지(㎍/㎥)와 등급. 등급은 환경부 예보 기준이고 두 값 중 나쁜 쪽을 따른다.
 *
 * @param pm10 미세먼지. 점검 중이면 null
 * @param pm25 초미세먼지. 점검 중이면 null
 */
public record FineDust(Integer pm10, Integer pm25, Grade grade) {

    public enum Grade {
        GOOD,
        NORMAL,
        BAD,
        VERY_BAD
    }

    public static FineDust of(Integer pm10, Integer pm25) {
        if (pm10 == null && pm25 == null) throw new IllegalStateException("미세먼지 값이 없습니다.");
        int level = Math.max(level(pm10, 30, 80, 150), level(pm25, 15, 35, 75));
        return new FineDust(pm10, pm25, Grade.values()[level]);
    }

    private static int level(Integer value, int good, int normal, int bad) {
        if (value == null || value <= good) return 0;
        if (value <= normal) return 1;
        return value <= bad ? 2 : 3;
    }
}
