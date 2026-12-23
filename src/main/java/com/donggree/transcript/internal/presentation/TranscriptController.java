package com.donggree.transcript.internal.presentation;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.global.logging.RequestDiagnostics;
import com.donggree.transcript.internal.application.ReportDepartmentService;
import com.donggree.transcript.internal.application.TranscriptCommandService;
import com.donggree.transcript.internal.application.TranscriptUploadTelemetry;
import com.donggree.transcript.internal.application.command.CourseRecordCreateCommand;
import com.donggree.transcript.internal.application.command.ParsedTranscriptData;
import com.donggree.transcript.internal.application.command.TranscriptCreateResult;
import com.donggree.transcript.internal.application.command.TranscriptParseResult;
import com.donggree.transcript.internal.application.command.TranscriptUpdateResult;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.application.query.TranscriptQueryService;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel;
import com.donggree.transcript.internal.application.readmodel.TranscriptReportReadModel.RawSemesterGroup;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.presentation.dto.CourseRecordUpdateRequest;
import com.donggree.transcript.internal.presentation.dto.CourseRecordUpdateResponse;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentRequest;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptCreateResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.CourseRecord;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.Meta;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse.SemesterCourses;
import com.donggree.transcript.internal.presentation.swagger.TranscriptApi;
import com.donggree.user.UserIdentityService;
import com.donggree.user.UserLookupService;
import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** 성적표(학업정보) 조회·등록·수정 API. 동국대 학생(SUPER_ADMIN 포함)만 쓰며, 교직원·외부인은 403(USER403_2)이다. */
@RestController
@RequestMapping("/api/users/me/reports")
@RequiredArgsConstructor
public class TranscriptController implements TranscriptApi {
    private static final List<String> REQUIRED_PDF_FIELDS =
            List.of("학번", "성명", "학적상태", "교육과정 적용년도", "총취득학점", "평점평균", "이수학기");

    private final TranscriptQueryService transcriptQueryService;
    private final TranscriptCommandService transcriptCommandService;
    private final ReportDepartmentService reportDepartmentService;
    private final CurriculumLookupService curriculumLookupService;
    private final UserIdentityService memberIdentityService;
    private final UserLookupService userLookupService;
    private final TranscriptUploadTelemetry telemetry;

    @Override
    @GetMapping
    public ApiResponse<TranscriptReportResponse> getTranscriptReport(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, report(memberId));
    }

    @Override
    @GetMapping("/departments")
    public ApiResponse<List<ReportDepartmentResponse>> getReportDepartments(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                reportDepartmentService.findSelectable(memberId).stream()
                        .map(ReportDepartmentResponse::from)
                        .toList());
    }

    @Override
    @PutMapping("/department")
    public ApiResponse<TranscriptReportResponse> changeReportDepartment(
            @LoginMemberId Long memberId, @RequestBody ReportDepartmentRequest request) {
        userLookupService.requireDonggukStudent(memberId);
        reportDepartmentService.change(memberId, request.departmentId(), request.track());
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, report(memberId));
    }

    private TranscriptReportResponse report(Long memberId) {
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

    @Override
    @PutMapping
    public ApiResponse<TranscriptCreateResponse> createTranscript(
            @LoginMemberId Long memberId, @RequestParam(value = "file", required = false) MultipartFile file) {
        RequestDiagnostics.stage("pdf_upload_student_check");
        // 학생이 아니면 PDF를 파싱하기 전에 막는다. 본인 확인(validatePdfOwner)도 학생이 아니면 거절한다.
        userLookupService.requireDonggukStudent(memberId);
        RequestDiagnostics.stage("pdf_upload_read");
        if (file == null || file.isEmpty()) {
            throw new GeneralException(TranscriptErrorCode.PDF_FILE_REQUIRED);
        }
        try {
            byte[] pdfBytes = file.getBytes();
            RequestDiagnostics.stage("pdf_upload_parse");
            TranscriptParseResult parseResult = transcriptCommandService.parseTranscript(pdfBytes);
            ParsedTranscriptData parsed = parseResult.parsedData();
            Map<String, String> meta = parsed.meta();

            String pdfStudentId = meta.get("학번");
            String pdfName = meta.get("성명");
            List<String> missingFields = REQUIRED_PDF_FIELDS.stream()
                    .filter(field -> meta.get(field) == null)
                    .toList();
            if (!missingFields.isEmpty()) {
                RequestDiagnostics.pdfMissingFields(memberId, missingFields);
                throw new GeneralException(TranscriptErrorCode.PDF_PARSING_FAILED);
            }
            RequestDiagnostics.stage("pdf_upload_owner_check");
            memberIdentityService.validatePdfOwner(memberId, pdfStudentId, pdfName);

            RequestDiagnostics.stage("pdf_upload_curriculum_lookup");
            // 학과 연결 실패는 졸업 판정만 제한한다. 본인 확인을 마친 성적표와 원문은 보존한다.
            Long deptId = curriculumLookupService
                    .findDepartmentId(
                            meta.get("학과"), parsed.admissionYear(), parsed.engineeringCertified(), meta.get("대학"))
                    .orElse(null);
            Long sub1Id = curriculumLookupService
                    .findDepartmentId(meta.get("부전공1"), parsed.admissionYear(), false, null)
                    .orElse(null);
            Long sub2Id = curriculumLookupService
                    .findDepartmentId(meta.get("부전공2"), parsed.admissionYear(), false, null)
                    .orElse(null);
            Long dual1Id = curriculumLookupService
                    .findDepartmentId(meta.get("복수1"), parsed.admissionYear(), true, null)
                    .orElse(null);
            Long dual2Id = curriculumLookupService
                    .findDepartmentId(meta.get("복수2"), parsed.admissionYear(), true, null)
                    .orElse(null);

            RequestDiagnostics.stage("pdf_upload_prepare");
            TranscriptCreateData createData = transcriptCommandService.buildCreateData(
                    memberId, parseResult.rawDataJson(), parsed, deptId, sub1Id, sub2Id, dual1Id, dual2Id);

            List<CourseRecordCreateCommand> courses = parsed.courses().stream()
                    .map(c -> new CourseRecordCreateCommand(
                            c.semester(),
                            c.category(),
                            (c.area() == null || c.area().isBlank()) ? null : c.area(),
                            c.courseCode(),
                            c.courseName(),
                            c.credits(),
                            Grade.fromValue(c.grade()),
                            c.retake()))
                    .toList();

            // 서비스 프록시에서 트랜잭션 커밋이 끝날 때까지 이 단계를 유지한다.
            RequestDiagnostics.stage("pdf_upload_persist");
            TranscriptCreateResult result =
                    transcriptCommandService.createTranscript(createData, courses, pdfStudentId, pdfName);
            RequestDiagnostics.stage("pdf_upload_response");
            RequestDiagnostics.uploadCommitted();
            telemetry.saved(
                    file.getSize(),
                    courses.size(),
                    result.creditGap(),
                    parseResult.gradeReviewCourses().size(),
                    deptId != null);
            return ApiResponse.onSuccess(
                    GeneralSuccessCode.CREATED,
                    new TranscriptCreateResponse(
                            result.totalCredits(),
                            result.recordedCredits(),
                            result.creditGap(),
                            parseResult.gradeReviewCourses().stream()
                                    .map(c -> new TranscriptCreateResponse.GradeReviewCourse(
                                            c.semester(), c.courseCode(), c.courseName()))
                                    .toList()));

        } catch (IOException e) {
            throw new GeneralException(TranscriptErrorCode.INVALID_PDF_FILE, e, "pdf_upload_read");
        }
    }

    @Override
    @PatchMapping
    public ApiResponse<CourseRecordUpdateResponse> updateCourseRecords(
            @LoginMemberId Long memberId, @Valid @RequestBody CourseRecordUpdateRequest request) {
        userLookupService.requireDonggukStudent(memberId);
        List<CourseRecordCreateCommand> courses = request.courses().stream()
                .map(item -> {
                    try {
                        return new CourseRecordCreateCommand(
                                item.semester(),
                                item.courseType(),
                                (item.areaName() == null || item.areaName().isBlank()) ? null : item.areaName(),
                                item.courseCode(),
                                item.courseName(),
                                item.credits(),
                                Grade.fromValue(item.grade()),
                                item.retake());
                    } catch (IllegalArgumentException e) {
                        throw new GeneralException(TranscriptErrorCode.INVALID_COURSE_DATA, e, "course_validation");
                    }
                })
                .toList();

        TranscriptUpdateResult result = transcriptCommandService.replaceCourseRecords(memberId, courses);

        List<SemesterCourses> updatedCourses = result.semesterGroups().stream()
                .map(g -> new SemesterCourses(g.semester(), toCourseRecords(g)))
                .toList();

        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                new CourseRecordUpdateResponse(result.totalCredits(), result.gpa(), updatedCourses));
    }

    private String deptName(Map<Long, String> map, Long id) {
        return id != null ? map.get(id) : null;
    }

    private List<CourseRecord> toCourseRecords(RawSemesterGroup group) {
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
