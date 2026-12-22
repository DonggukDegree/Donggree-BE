package com.donggree.roadmap.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.PlannedCourse;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.graduation.RequirementKey;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.transcript.TranscriptLookupService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 수강 계획을 졸업 판정 입력으로 바꿔 결과를 함께 돌려준다. */
@Component
@RequiredArgsConstructor
class RoadmapEvaluator {

    private final PlannedGraduationService plannedGraduationService;
    private final TranscriptLookupService transcriptLookupService;

    RoadmapReadModel evaluate(Long memberId, RoadmapPlan plan) {
        List<PlannedCourse> courses =
                plan.courses().stream().map(RoadmapEvaluator::toPlanned).toList();
        var graduation = plannedGraduationService.evaluate(memberId, courses);
        int completedSemesters = transcriptLookupService
                .findCompletedSemestersByMemberId(memberId)
                .orElse(0);
        return new RoadmapReadModel(plan, graduation, completedSemesters);
    }

    private static PlannedCourse toPlanned(RoadmapPlan.Course course) {
        return new PlannedCourse(
                course.id(),
                course.semester(),
                requirement(course.requirementKey()),
                course.courseCode().isEmpty() ? null : course.courseCode(),
                course.credits(),
                course.english());
    }

    private static RequirementKey requirement(String key) {
        try {
            return RequirementKey.parse(key);
        } catch (IllegalArgumentException ex) {
            throw new GeneralException(RoadmapErrorCode.INVALID_PLAN, ex, "application");
        }
    }
}
