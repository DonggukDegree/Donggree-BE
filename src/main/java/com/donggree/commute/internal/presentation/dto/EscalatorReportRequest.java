package com.donggree.commute.internal.presentation.dto;

import jakarta.validation.constraints.NotNull;

/** @param stopped 멈췄으면 true, 운행 중이면 false */
public record EscalatorReportRequest(@NotNull Boolean stopped) {}
