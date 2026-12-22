package com.donggree.transcript.internal.presentation.dto;

/**
 * PUT /api/users/me/reports/department 요청 DTO.
 *
 * @param departmentId 졸업 요건을 확인할 학과. null이면 성적표의 원래 학과로 되돌린다
 */
public record ReportDepartmentRequest(Long departmentId) {}
