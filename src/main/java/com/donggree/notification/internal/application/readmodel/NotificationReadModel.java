package com.donggree.notification.internal.application.readmodel;

import com.donggree.notification.internal.domain.NotificationTopic;
import java.time.LocalDateTime;

public record NotificationReadModel(
        Long id, NotificationTopic topic, String title, String link, boolean read, LocalDateTime createdAt) {}
