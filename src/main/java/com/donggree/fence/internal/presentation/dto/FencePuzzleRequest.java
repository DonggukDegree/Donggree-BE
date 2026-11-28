package com.donggree.fence.internal.presentation.dto;

import jakarta.validation.constraints.NotNull;

/** @param size 5, 7, 10 중 하나 */
public record FencePuzzleRequest(@NotNull Integer size) {}
