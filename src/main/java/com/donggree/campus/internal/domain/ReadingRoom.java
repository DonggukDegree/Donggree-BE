package com.donggree.campus.internal.domain;

/** 서울캠퍼스 열람실 한 곳의 좌석 수. */
public record ReadingRoom(Library library, String name, int floor, int available, int total) {

    /** 중앙도서관과 법학도서관 */
    public enum Library {
        CENTRAL,
        LAW
    }
}
