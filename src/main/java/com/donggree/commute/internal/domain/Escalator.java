package com.donggree.commute.internal.domain;

import java.util.regex.Pattern;
import lombok.Getter;

/** 상태를 알려주는 에스컬레이터. 등교할 때 많이 지나는 출구만 둔다. */
@Getter
public enum Escalator {
    CHUNGMURO_1("충무로", 1),
    DONGGUK_6("동대입구", 6);

    private final String station;
    private final int exit;
    private final Pattern exitPattern;

    Escalator(String station, int exit) {
        this.station = station;
        this.exit = exit;
        this.exitPattern = Pattern.compile("(^|\\D)" + exit + "번\\s*(출구|출입구)");
    }

    /**
     * 공식 데이터의 한 대가 이 출구의 에스컬레이터인지 확인한다.
     *
     * @param stationName 역 이름. 호선이 붙어 온다. 예: 서울역(1)
     * @param position    설치 위치. 예: 4번 출입구
     */
    public boolean matches(String stationName, String position) {
        return stationName.replaceAll("\\(.*", "").replaceAll("역$", "").strip().equals(station)
                && exitPattern.matcher(position).find();
    }
}
