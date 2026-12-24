package com.donggree.transcript.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.transcript.internal.application.ReportDepartmentService;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentRequest;
import com.donggree.transcript.internal.presentation.dto.ReportDepartmentResponse;
import com.donggree.transcript.internal.presentation.dto.TranscriptReportResponse;
import com.donggree.transcript.internal.presentation.swagger.ReportDepartmentApi;
import com.donggree.user.UserLookupService;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 수강 로드맵을 공개한 경우에만 졸업 요건 기준 학과의 조회와 변경 경로를 등록한다. */
@RestController
@RequestMapping("/api/users/me/reports")
@ConditionalOnProperty(prefix = "app.features", name = "roadmap", havingValue = "true")
@RequiredArgsConstructor
public class ReportDepartmentController implements ReportDepartmentApi {
    private final ReportDepartmentService reportDepartmentService;
    private final UserLookupService userLookupService;
    private final TranscriptReportAssembler reportAssembler;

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
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, reportAssembler.report(memberId));
    }
}
