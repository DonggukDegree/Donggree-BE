package com.donggree.roadmap.internal.presentation.dto;

import jakarta.validation.constraints.NotNull;

public record RoadmapDepartmentRequest(@NotNull Long departmentId) {}
