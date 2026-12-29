package com.donggree.club.internal.application;

/** 목록 정렬. 같은 값끼리는 이름순, 그다음 ID순이다. */
public enum ClubSort {
    /** 기본값. 기간 모집 중(마감 빠른 순) → 상시모집 → 나머지 */
    DEADLINE,
    /** 동아리 정보와 모집 정보 중 최근 변경순 */
    UPDATED,
    /** 전체 회원의 찜 많은 순 */
    FAVORITES,
    /** 창립일 오래된 순. 창립일 모름은 맨 뒤 */
    OLDEST,
    // 이전 화면에서 보낸 이름순과 인원 많은 순 요청도 처리한다.
    NAME,
    MEMBERS
}
