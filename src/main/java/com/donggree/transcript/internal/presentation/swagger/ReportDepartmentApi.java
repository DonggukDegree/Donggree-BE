package com.donggree.transcript.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentRequest;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Transcript")
public interface ReportDepartmentApi {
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
