package com.donggree.transcript.internal.presentation.dto;

import com.donggree.curriculum.StudentTrack;

/**
 * PUT /api/users/me/reports/department 요청 DTO.
 *
 * @param departmentId 졸업 요건을 확인할 학과. null이면 성적표의 원래 학과로 되돌린다
 * @param track 학과 목록의 tracks에서 고른 과정. 과정을 나누지 않는 학과면 null
 */
public record ReportDepartmentRequest(Long departmentId, StudentTrack track) {}
