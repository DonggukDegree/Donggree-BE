package com.donggree.transcript.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.transcript.internal.presentation.dto.CourseRecordUpdateRequest;
import com.donggree.transcript.internal.presentation.dto.CourseRecordUpdateResponse;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentRequest;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptCreateResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.media.SchemaProperty;
import io.swagger.v3.oas.annotations.parameters.RequestBody;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;

@Tag(name = "Transcript", description = "성적표 관리")
public interface TranscriptApi {

    @Operation(
            summary = "학업 리포트 생성",
            description = "취득교과목 영역별 분류표 PDF를 업로드하여 성적표를 생성한다. " + "기존 성적표가 있으면 소프트 삭제 후 새로 생성한다. "
                    + "응답의 creditGap은 총취득학점 - 파싱된 취득학점 합(P 포함, F·NP 제외)이다. "
                    + "gradeReviewCourses에는 F 평가방식을 자동 구분하지 못한 과목을 반환한다.")
    @RequestBody(
            content =
                    @Content(
                            mediaType = MediaType.MULTIPART_FORM_DATA_VALUE,
                            schemaProperties =
                                    @SchemaProperty(
                                            name = "file",
                                            schema =
                                                    @Schema(
                                                            type = "string",
                                                            format = "binary",
                                                            description = "성적표 PDF 파일"))))
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "201", description = "성적표 생성 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "유효하지 않은 PDF 파일 또는 파싱 실패")
    })
    ApiResponse<TranscriptCreateResponse> createTranscript(@Parameter(hidden = true) Long memberId, MultipartFile file);

    @Operation(
            summary = "사용자 학업 정보 조회",
            description = "로그인한 회원의 성적표 메타 정보와 수강 이력 전체를 조회한다. "
                    + "메타에는 단과대학명·학과·총취득학점·평점 평균·성적표 생성/수정 시각이 포함된다. "
                    + "전공·복수1 평점은 현재 수강 이력으로 계산하며 계산 가능한 학점이 없으면 null이다. "
                    + "수강 이력은 학기 오름차순으로 그룹핑하여 반환한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "성적표 없음")
    })
    ApiResponse<TranscriptReportResponse> getTranscriptReport(@Parameter(hidden = true) Long memberId);

    @Operation(
            summary = "사용자 학업 정보 수정",
            description = "변경 후의 전체 수강 이력 목록을 받아 기존 이력을 통째 치환한다. "
                    + "목록에 없는 기존 이력은 삭제, 새 항목은 추가되어 수정·삭제·추가를 한 번에 반영한다. "
                    + "치환 후 총취득학점과 평점 평균(GPA)을 재계산하여 전체 수강 이력과 함께 반환한다. "
                    + "메타 정보는 수정할 수 없다. 성적표가 없으면 404를 반환한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "수강 이력 수정 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
                responseCode = "400",
                description = "유효하지 않은 이수구분 또는 성적 값"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "성적표 없음")
    })
    ApiResponse<CourseRecordUpdateResponse> updateCourseRecords(
            @Parameter(hidden = true) Long memberId, CourseRecordUpdateRequest request);

    @Operation(
            summary = "졸업 요건을 확인할 학과 목록 조회",
            description =
                    "학생의 교육과정 적용년도에 맞는 졸업 요건이 있는 학과를 단과대, 학과 이름순으로 조회한다. 복수전공 중인 학과는 빠진다. 심화과정과 일반과정을 나누는 학과는 고를 수 있는 과정을 tracks로 준다. 원래 학과는 성적표의 과정을 따르므로 비어 있다.")
    ApiResponse<List<ReportDepartmentResponse>> getReportDepartments(@Parameter(hidden = true) Long memberId);

    @Operation(
            summary = "졸업 요건을 확인할 학과 변경",
            description =
                    "성적표의 원래 학과는 그대로 두고 졸업 요건 기준만 바꾼다. 과정을 나누는 학과면 tracks에 있는 과정 중 하나를 track으로 함께 보내고, 나누지 않는 학과면 track을 비운다. 제1전공 과목은 모두 이수구분 일교, 이수영역 자선이 되고 수강 로드맵에 담은 과목은 비워진다. "
                            + "departmentId가 null이면 원래 학과와 이수구분, 이수영역으로 되돌린다. 고를 수 없는 학과면 400(TRANSCRIPT400_6)을 반환한다.")
    ApiResponse<TranscriptReportResponse> changeReportDepartment(
            @Parameter(hidden = true) Long memberId, ReportDepartmentRequest request);
}
