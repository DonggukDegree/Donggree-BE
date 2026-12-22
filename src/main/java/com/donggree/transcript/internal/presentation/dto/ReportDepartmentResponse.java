package com.donggree.transcript.internal.presentation.dto;

import com.donggree.curriculum.DepartmentView;

/** GET /api/users/me/reports/departments 응답 항목. */
public record ReportDepartmentResponse(Long id, String collegeName, String departmentName) {
    public static ReportDepartmentResponse from(DepartmentView source) {
        return new ReportDepartmentResponse(source.id(), source.collegeName(), source.departmentName());
    }
}
