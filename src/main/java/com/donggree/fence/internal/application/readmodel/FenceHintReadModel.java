package com.donggree.fence.internal.application.readmodel;

/** @param kind WRONG(틀린 표시) / FENCE(울타리 자리) / CROSS(울타리가 없는 자리) */
public record FenceHintReadModel(int edge, String kind, int hintsUsed, int hintsRemaining) {}
