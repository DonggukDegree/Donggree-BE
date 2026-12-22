package com.donggree.notification.internal.presentation.dto;

import jakarta.validation.constraints.NotNull;

public record NotificationSettingRequest(@NotNull Boolean on) {}
