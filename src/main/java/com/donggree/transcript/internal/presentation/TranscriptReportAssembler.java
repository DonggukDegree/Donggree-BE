package com.donggree.transcript.internal.presentation;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.transcript.internal.application.query.TranscriptQueryService;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel.RawSemesterGroup;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.CourseRecord;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.Meta;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.SemesterCourses;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 성적표 조회와 기준 학과 변경 후 응답에 같은 학과명과 수강 이력을 사용한다. */
@Component
@RequiredArgsConstructor
public class TranscriptReportAssembler {
    private final TranscriptQueryService transcriptQueryService;
    private final CurriculumLookupService curriculumLookupService;

    TranscriptReportResponse report(Long memberId) {
        TranscriptReportReadModel raw = transcriptQueryService.getTranscriptRawReport(memberId);

        List<Long> deptIds = Stream.of(
                        raw.meta().departmentId(),
                        raw.meta().reportDepartmentId(),
                        raw.meta().subMajor1Id(),
                        raw.meta().subMajor2Id(),
                        raw.meta().dualMajor1Id(),
                        raw.meta().dualMajor2Id())
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        Map<Long, String> deptNameMap = curriculumLookupService.findDepartmentNamesByIds(deptIds);
        String collegeName = curriculumLookupService
                .findCollegeNameByDepartmentId(raw.meta().departmentId())
                .orElse(raw.meta().pdfCollegeName());
        String departmentName = deptName(deptNameMap, raw.meta().departmentId());

        Meta meta = new Meta(
                raw.meta().admissionYear(),
                collegeName,
                departmentName != null ? departmentName : raw.meta().pdfDepartment(),
                raw.meta().reportDepartmentId(),
                curriculumLookupService
                        .findCollegeNameByDepartmentId(raw.meta().reportDepartmentId())
                        .orElse(null),
                deptName(deptNameMap, raw.meta().reportDepartmentId()),
                raw.meta().reportTrack(),
                deptName(deptNameMap, raw.meta().subMajor1Id()),
                deptName(deptNameMap, raw.meta().subMajor2Id()),
                deptName(deptNameMap, raw.meta().dualMajor1Id()),
                deptName(deptNameMap, raw.meta().dualMajor2Id()),
                raw.meta().academicStatus(),
                raw.meta().totalCredits(),
                raw.meta().gpa(),
                raw.meta().majorGpa(),
                raw.meta().dualMajor1Gpa(),
                raw.meta().completedSemesters(),
                raw.meta().createdAt(),
                raw.meta().updatedAt());

        List<SemesterCourses> courses = raw.semesterGroups().stream()
                .map(g -> new SemesterCourses(g.semester(), toCourseRecords(g)))
                .toList();

        return new TranscriptReportResponse(meta, courses);
    }

    private String deptName(Map<Long, String> map, Long id) {
        return id != null ? map.get(id) : null;
    }

    static List<CourseRecord> toCourseRecords(RawSemesterGroup group) {
        return group.records().stream()
                .map(r -> new CourseRecord(
                        r.id(),
                        r.courseCode(),
                        r.courseName(),
                        r.credits(),
                        r.courseType(),
                        r.originalCourseType(),
                        r.areaName(),
                        r.grade(),
                        r.retake()))
                .toList();
    }
}
