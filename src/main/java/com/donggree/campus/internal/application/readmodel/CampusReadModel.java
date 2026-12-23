package com.donggree.campus.internal.application.readmodel;

import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.Weather;
import java.util.List;

/** 받지 못했거나 너무 오래된 정보는 null(날씨, 미세먼지)이거나 빈 목록이다. */
public record CampusReadModel(
        Weather weather,
        FineDust fineDust,
        List<ReadingRoom> readingRooms,
        List<CafeteriaMenu> cafeterias,
        List<AcademicEvent> events) {

    /** @param meals 오늘 메뉴. 쉬는 날이면 빈 목록, 식단을 알 수 없으면 null */
    public record CafeteriaMenu(Cafeteria cafeteria, List<Meal> meals) {}
}
