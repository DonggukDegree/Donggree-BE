package com.donggree.notification.internal.application.command;

public record PushSubscriptionCommand(String endpoint, String p256dh, String auth) {}
