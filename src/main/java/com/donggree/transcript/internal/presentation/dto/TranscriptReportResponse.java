package com.donggree.transcript.internal.presentation.dto;

import com.donggree.curriculum.StudentTrack;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * GET /api/users/me/reports 응답 DTO.
 * reportDepartment는 학생이 졸업 요건을 확인하려고 고른 학과이며, 고르지 않았으면 관련 값이 모두 null이다.
 * originalCourseType은 학과를 바꾼 뒤 달라진 이수구분의 원래 값이며, 달라지지 않았으면 null이다.
 * 이 응답에서만 사용하는 중첩 타입은 내부 record로 정의한다.
 */
public record TranscriptReportResponse(Meta meta, List<SemesterCourses> courses) {

    public record Meta(
            int admissionYear,
            String collegeName,
            String department,
            Long reportDepartmentId,
            String reportCollegeName,
            String reportDepartment,
            StudentTrack reportTrack,
            String subMajor1,
            String subMajor2,
            String dualMajor1,
            String dualMajor2,
            String academicStatus,
            int totalCredits,
            BigDecimal gpa,
            BigDecimal majorGpa,
            BigDecimal dualMajor1Gpa,
            int completedSemesters,
            LocalDateTime createdAt,
            LocalDateTime updatedAt) {}

    public record SemesterCourses(String semester, List<CourseRecord> records) {}

    public record CourseRecord(
            Long id,
            String courseCode,
            String courseName,
            int credits,
            String courseType,
            String originalCourseType,
            String areaName,
            String grade,
            boolean retake) {}
}
