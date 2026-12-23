package com.donggree.notification.internal.application.command;

import com.donggree.notification.internal.domain.NotificationTopic;

public record AdminNotificationCommand(NotificationTopic topic, String title, String link) {}
