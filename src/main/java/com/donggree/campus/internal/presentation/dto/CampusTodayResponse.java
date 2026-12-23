package com.donggree.campus.internal.presentation.dto;

import com.donggree.campus.internal.application.readmodel.CampusReadModel;
import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.Weather;
import java.util.List;

/** 오늘의 캠퍼스. 받지 못한 정보는 weather와 fineDust는 null, 나머지는 빈 목록이다. */
public record CampusTodayResponse(
        Weather weather,
        FineDust fineDust,
        List<ReadingRoom> readingRooms,
        List<CafeteriaItem> cafeterias,
        List<AcademicEvent> events) {

    public static CampusTodayResponse from(CampusReadModel campus) {
        return new CampusTodayResponse(
                campus.weather(),
                campus.fineDust(),
                campus.readingRooms(),
                campus.cafeterias().stream()
                        .map(menu -> new CafeteriaItem(
                                menu.cafeteria(),
                                menu.cafeteria().getDisplayName(),
                                menu.cafeteria().getSourceUrl(),
                                menu.meals()))
                        .toList(),
                campus.events());
    }

    /** @param meals 오늘 메뉴. 쉬는 날이면 빈 목록, 식단을 알 수 없으면 null */
    public record CafeteriaItem(Cafeteria id, String name, String sourceUrl, List<Meal> meals) {}
}
