package com.donggree.notification.internal.application;

import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 회원이 탈퇴하면 알림과 수신 설정, 기기 구독을 모두 지운다. 재처리되어도 결과가 같다(멱등). */
@Component
@RequiredArgsConstructor
public class NotificationMemberWithdrawnListener {

    private final NotificationService notificationService;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        notificationService.deleteAllOfMember(event.memberId());
    }
}
