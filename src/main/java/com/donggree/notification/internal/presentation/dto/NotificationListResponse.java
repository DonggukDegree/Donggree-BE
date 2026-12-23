package com.donggree.notification.internal.presentation.dto;

import com.donggree.notification.internal.application.readmodel.NotificationReadModel;
import com.donggree.notification.internal.domain.NotificationTopic;
import java.time.LocalDateTime;
import java.util.List;

public record NotificationListResponse(List<Item> notifications) {

    public record Item(
            Long id, NotificationTopic topic, String title, String link, boolean read, LocalDateTime createdAt) {}

    public static NotificationListResponse from(List<NotificationReadModel> notifications) {
        return new NotificationListResponse(notifications.stream()
                .map(item ->
                        new Item(item.id(), item.topic(), item.title(), item.link(), item.read(), item.createdAt()))
                .toList());
    }
}
