package com.donggree.campus.internal.domain;

import java.util.List;

/**
 * 한 식당의 한 끼 한 코너.
 *
 * @param time   끼니. 예: 중식
 * @param corner 코너 이름. 없으면 빈 문자열
 * @param price  가격 문구. 메뉴마다 가격이 다르면 메뉴에 적고 빈 문자열
 */
public record Meal(String time, String corner, String price, List<String> menus) {}
