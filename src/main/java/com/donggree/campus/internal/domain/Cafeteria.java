package com.donggree.campus.internal.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/** 서울캠퍼스 식당. */
@Getter
@RequiredArgsConstructor
public enum Cafeteria {
    SANGNOK_3("상록원 3층", "https://dgucoop.dongguk.edu/store/store.php?w=4&l=1"),
    SANGNOK_1("상록원 1층", "https://dgucoop.dongguk.edu/store/store.php?w=4&l=1"),
    DFLEX("D-Flex", "https://www.dongguk.edu/article/FOODDFLEX/list"),
    /** 주간 식단표가 그림으로만 올라와 메뉴를 읽지 못하고 식단표로 연결한다. */
    NAMSAN("남산학사", "https://dorm.dongguk.edu/article/food/list");

    private final String displayName;
    /** 학교가 식단을 올리는 화면 */
    private final String sourceUrl;
}
