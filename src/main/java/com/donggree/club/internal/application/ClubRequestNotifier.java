package com.donggree.club.internal.application;

import com.donggree.club.internal.application.event.ClubRequestSubmittedEvent;

/** 동아리 요청 운영 알림 포트. 알림 실패가 요청 접수를 되돌리지 않도록 구현체는 예외를 밖으로 던지지 않는다. */
public interface ClubRequestNotifier {

    void notifyClubRequestSubmitted(ClubRequestSubmittedEvent event);
}
