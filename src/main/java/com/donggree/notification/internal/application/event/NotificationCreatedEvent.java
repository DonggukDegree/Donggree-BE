package com.donggree.notification.internal.application.event;

/** 알림 한 건이 저장됐다. 이벤트 저장 칸이 255자라 내용 대신 ID만 담는다. */
public record NotificationCreatedEvent(Long notificationId) {}
