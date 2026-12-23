package com.donggree.roadmap.internal.presentation.dto;

import com.donggree.curriculum.StudentTrack;
import jakarta.validation.constraints.NotNull;

/** @param track 학과 목록의 tracks에서 고른 과정. 과정을 나누지 않는 학과면 null */
public record RoadmapDepartmentRequest(@NotNull Long departmentId, StudentTrack track) {}
