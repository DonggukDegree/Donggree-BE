package com.donggree.notification.internal.presentation.dto;

import com.donggree.notification.internal.application.command.PushSubscriptionCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PushSubscribeRequest(
        @NotBlank @Size(max = 1000) String endpoint,
        @NotBlank @Size(max = 100) String p256dh,
        @NotBlank @Size(max = 40) String auth) {

    public PushSubscriptionCommand toCommand() {
        return new PushSubscriptionCommand(endpoint, p256dh, auth);
    }
}
