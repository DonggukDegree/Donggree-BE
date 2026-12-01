package com.donggree.user.internal.application;

import com.donggree.user.internal.application.event.StaffApprovalRequestedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 교직원 승인 요청이 커밋된 뒤 비동기로 운영 알림을 보낸다. 가입 요청 응답 시간에 외부 호출이 끼지 않는다. */
@Component
@RequiredArgsConstructor
public class StaffApprovalRequestedEventListener {

    private final StaffApprovalNotifier notifier;

    @ApplicationModuleListener
    void on(StaffApprovalRequestedEvent event) {
        notifier.notifyStaffApprovalRequested(event);
    }
}
