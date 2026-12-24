package com.donggree.notification.internal.presentation.dto;

import com.donggree.notification.internal.domain.NotificationTopic;
import java.util.Map;

public record NotificationSettingsResponse(Map<NotificationTopic, Boolean> settings) {}
