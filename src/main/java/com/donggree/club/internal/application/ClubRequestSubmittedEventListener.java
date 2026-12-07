package com.donggree.club.internal.application;

import com.donggree.club.internal.application.event.ClubRequestSubmittedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 동아리 요청이 커밋된 뒤 비동기로 운영 알림을 보낸다. 요청 응답 시간에 외부 호출이 끼지 않는다. */
@Component
@RequiredArgsConstructor
public class ClubRequestSubmittedEventListener {

    private final ClubRequestNotifier notifier;

    @ApplicationModuleListener
    void on(ClubRequestSubmittedEvent event) {
        notifier.notifyClubRequestSubmitted(event);
    }
}
