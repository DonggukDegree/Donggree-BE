package com.donggree.fence.internal.application.command;

/** @param state 변마다 '0' 미정, '1' 울타리, '2' X */
public record FenceHintCommand(String token, String state) {}
