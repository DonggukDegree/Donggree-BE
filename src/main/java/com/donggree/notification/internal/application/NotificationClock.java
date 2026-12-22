package com.donggree.notification.internal.application;

import java.time.LocalDateTime;

/** 알림 시각과 야간 판단 기준. 한국 시간으로 정한다. */
public interface NotificationClock {
    LocalDateTime now();
}
