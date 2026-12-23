package com.donggree.notification.internal.presentation.dto;

import com.donggree.notification.internal.application.command.AdminNotificationCommand;
import com.donggree.notification.internal.domain.NotificationTopic;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminNotificationSendRequest(
        @NotNull NotificationTopic topic,
        @NotBlank @Size(max = 100) String title,
        @NotBlank @Size(max = 200) String link) {

    public AdminNotificationCommand toCommand() {
        return new AdminNotificationCommand(topic, title.strip(), link.strip());
    }
}
