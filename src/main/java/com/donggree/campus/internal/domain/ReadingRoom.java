package com.donggree.campus.internal.domain;

/** 중앙도서관 열람실 한 곳의 좌석 수. */
public record ReadingRoom(String name, int available, int total) {}
