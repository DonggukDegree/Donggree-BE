package com.donggree.fence.internal.application.command;

/** @param state 변마다 '0' 미정, '1' 울타리, '2' X. 판정에는 울타리만 쓴다. */
public record FenceCompletionCommand(String token, String state) {}
