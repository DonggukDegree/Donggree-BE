package com.donggree.roadmap.internal.presentation.dto;

import com.donggree.curriculum.StudentTrack;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.roadmap.internal.application.readmodel.RoadmapReadModel;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import java.util.List;

public record RoadmapResponse(
        Plan plan,
        int earnedCredits,
        int targetCredits,
        int completedSemesters,
        List<Group> groups,
        List<Check> checks,
        List<CourseResult> courseResults,
        boolean accuracyWarning,
        Freshman freshman) {

    /** 성적표 없이 로드맵을 쓰는 신입생이 고른 학과. 성적표가 있으면 null이다. */
    public record Freshman(
            int admissionYear, Long departmentId, String collegeName, String departmentName, StudentTrack track) {}

    public record Plan(List<Semester> semesters, List<Course> courses, List<String> checkedKeys) {}

    public record Semester(String id, Integer goal, Integer goalOrder, boolean added) {}

    public record Course(
            String id,
            String requirementKey,
            String semester,
            String name,
            String courseCode,
            String alternative,
            int credits,
            boolean english) {}

    public record Group(String courseType, String name, int remainingCredits, List<Item> items) {}

    public record Item(
            String key,
            String kind,
            String name,
            int remainingCredits,
            List<String> areaNames,
            List<String> prerequisiteKeys) {}

    public record Check(String key, String name, boolean satisfied) {}

    public record CourseResult(String id, String codeStatus, String classifiedAs, List<String> warnings) {}

    public static RoadmapResponse from(RoadmapReadModel source) {
        PlannedGraduationView graduation = source.graduation();
        return new RoadmapResponse(
                plan(source.plan()),
                graduation.earnedCredits(),
                graduation.targetCredits(),
                source.completedSemesters(),
                graduation.groups().stream().map(RoadmapResponse::group).toList(),
                graduation.checks().stream()
                        .map(check -> new Check(check.key(), check.name(), check.satisfied()))
                        .toList(),
                graduation.courses().stream()
                        .map(course -> new CourseResult(
                                course.id(), course.codeStatus().name(), course.classifiedAs(), course.warnings()))
                        .toList(),
                graduation.accuracyWarning(),
                freshman(source.freshman()));
    }

    private static Freshman freshman(RoadmapReadModel.Freshman source) {
        return source == null
                ? null
                : new Freshman(
                        source.admissionYear(),
                        source.departmentId(),
                        source.collegeName(),
                        source.departmentName(),
                        source.track());
    }

    private static Plan plan(RoadmapPlan plan) {
        return new Plan(
                plan.semesters().stream()
                        .map(s -> new Semester(s.id(), s.goal(), s.goalOrder(), s.added()))
                        .toList(),
                plan.courses().stream()
                        .map(c -> new Course(
                                c.id(),
                                c.requirementKey(),
                                c.semester(),
                                c.name(),
                                c.courseCode(),
                                c.alternative(),
                                c.credits(),
                                c.english()))
                        .toList(),
                plan.checkedKeys());
    }

    private static Group group(PlannedGraduationView.Group group) {
        return new Group(
                group.courseType(),
                group.name(),
                group.remainingCredits(),
                group.items().stream()
                        .map(item -> new Item(
                                item.key(),
                                item.kind().name(),
                                item.name(),
                                item.remainingCredits(),
                                item.areaNames(),
                                item.prerequisiteKeys()))
                        .toList());
    }
}
