package com.donggree.roadmap.internal.presentation.dto;

import com.donggree.roadmap.internal.application.readmodel.FreshmanDepartments;
import java.util.List;

public record RoadmapDepartmentsResponse(int admissionYear, List<Department> departments) {

    public record Department(Long id, String collegeName, String departmentName) {}

    public static RoadmapDepartmentsResponse from(FreshmanDepartments source) {
        return new RoadmapDepartmentsResponse(
                source.admissionYear(),
                source.departments().stream()
                        .map(department ->
                                new Department(department.id(), department.collegeName(), department.departmentName()))
                        .toList());
    }
}
