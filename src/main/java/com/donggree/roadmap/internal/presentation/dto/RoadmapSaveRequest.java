package com.donggree.roadmap.internal.presentation.dto;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** 수강 로드맵 전체 저장 요청. 값의 범위와 학기별 학점 상한은 도메인이 검증한다. */
public record RoadmapSaveRequest(
        @NotNull List<@NotNull @Valid Semester> semesters,
        @NotNull List<@NotNull @Valid Course> courses,
        @NotNull List<@NotNull String> checkedKeys) {

    public record Semester(@NotNull String id, Integer goal, Integer goalOrder, boolean added) {}

    public record Course(
            @NotNull String id,
            @NotNull String requirementKey,
            @NotNull String semester,
            String name,
            String courseCode,
            String alternative,
            int credits,
            boolean english) {}

    public RoadmapPlan toPlan() {
        try {
            return new RoadmapPlan(
                    semesters.stream()
                            .map(s -> new RoadmapPlan.Semester(s.id(), s.goal(), s.goalOrder(), s.added()))
                            .toList(),
                    courses.stream()
                            .map(c -> new RoadmapPlan.Course(
                                    c.id(),
                                    c.requirementKey(),
                                    c.semester(),
                                    c.name(),
                                    c.courseCode(),
                                    c.alternative(),
                                    c.credits(),
                                    c.english()))
                            .toList(),
                    checkedKeys);
        } catch (IllegalArgumentException ex) {
            throw new GeneralException(RoadmapErrorCode.INVALID_PLAN, ex, "presentation");
        }
    }
}
