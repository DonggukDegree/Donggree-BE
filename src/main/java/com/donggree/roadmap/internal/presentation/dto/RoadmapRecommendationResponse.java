package com.donggree.roadmap.internal.presentation.dto;

import com.donggree.roadmap.internal.application.readmodel.RoadmapRecommendations;
import java.util.List;

public record RoadmapRecommendationResponse(String departmentName, int nextSemesterNumber, List<Semester> semesters) {

    public record Semester(int number, List<Course> courses) {}

    public record Course(String courseCode, String name, int credits, String requirementKey) {}

    public static RoadmapRecommendationResponse from(RoadmapRecommendations source) {
        return new RoadmapRecommendationResponse(
                source.departmentName(),
                source.nextSemesterNumber(),
                source.semesters().stream()
                        .map(semester -> new Semester(
                                semester.number(),
                                semester.courses().stream()
                                        .map(course -> new Course(
                                                course.courseCode(),
                                                course.name(),
                                                course.credits(),
                                                course.requirementKey()))
                                        .toList()))
                        .toList());
    }
}
