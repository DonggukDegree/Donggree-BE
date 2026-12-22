package com.donggree.notification.internal.domain;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 알림 종류와 수신 설정 항목. 회원이 바꾸지 않은 항목은 기본값을 쓴다.
 * 광고성 정보와 야간 수신은 회원이 직접 켜야 하고, 매일 오는 미니 게임 알림도 원하는 회원만 켜게 꺼 둔다.
 */
@Getter
@AllArgsConstructor
public enum NotificationTopic {
    /** 알림 전체 받기. */
    ALL(true, false),
    SCHEDULE(true, true),
    REPORT(true, true),
    CLUB(true, true),
    MAP(true, true),
    GAME(false, true),
    POINT(true, true),
    NOTICE(true, true),
    MARKETING(false, true),
    /** 밤 9시부터 아침 8시에도 기기 알림 받기. */
    NIGHT(false, false);

    private final boolean defaultOn;
    /** 실제로 보내는 알림의 종류인지. 아니면 수신 설정 항목이다. */
    private final boolean sendable;
}
