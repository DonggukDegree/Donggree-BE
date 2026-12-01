package com.donggree.user.internal.application;

import com.donggree.user.internal.application.event.StaffApprovalRequestedEvent;

/** 교직원 승인 요청 운영 알림 포트. 알림 실패가 가입·유형 변경을 되돌리지 않도록 구현체는 예외를 밖으로 던지지 않는다. */
public interface StaffApprovalNotifier {

    void notifyStaffApprovalRequested(StaffApprovalRequestedEvent event);
}
