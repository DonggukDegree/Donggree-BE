package com.donggree.transcript.internal.application.readmodel;

import com.donggree.transcript.CourseRecordView;
import java.math.BigDecimal;
import java.util.List;

/** 같은 조회 시점의 판정 입력. 회원 조회에서는 JSON의 meta만 남긴다. */
public record TranscriptSnapshot(Header header, List<CourseRecordView> courses) {
    public record Header(
            Long id,
            Long memberId,
            Long departmentId,
            Long dualMajor1Id,
            Long dualMajor2Id,
            Long subMajor1Id,
            Long subMajor2Id,
            int admissionYear,
            String studentType,
            boolean engineeringCertified,
            int totalCredits,
            BigDecimal gpa,
            String englishLevel,
            boolean englishCourseTarget,
            Boolean completedEnglishResult,
            Boolean englishPassResult,
            boolean thesisStatus,
            boolean transfer,
            Integer teachingAptitudeCount,
            String metadata) {}

    public TranscriptSnapshot {
        courses = List.copyOf(courses);
    }
}
