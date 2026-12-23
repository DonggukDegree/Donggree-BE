package com.donggree.campus.internal.application;

import com.donggree.campus.internal.domain.ReadingRoom;
import java.util.List;

/** 중앙도서관 열람실 좌석 조회. 실패하면 예외를 던진다. */
public interface ReadingRoomClient {
    List<ReadingRoom> fetch();
}
