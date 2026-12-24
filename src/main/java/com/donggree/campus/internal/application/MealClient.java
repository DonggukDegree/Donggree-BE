package com.donggree.campus.internal.application;

import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.Meal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** 식단을 올리는 곳 하나. 실패하면 예외를 던진다. */
public interface MealClient {

    /** @return 식당별 그날의 메뉴. 쉬는 식당은 빈 목록, 아직 식단이 올라오지 않은 식당은 넣지 않는다 */
    Map<Cafeteria, List<Meal>> fetch(LocalDate date);
}
