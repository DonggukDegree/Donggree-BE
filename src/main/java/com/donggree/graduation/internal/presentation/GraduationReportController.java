package com.donggree.graduation.internal.presentation;

import com.donggree.curriculum.CourseType;
import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.graduation.internal.application.query.GraduationQueryService;
import com.donggree.graduation.internal.presentation.dto.AreaDetailResponse;
import com.donggree.graduation.internal.presentation.dto.GraduationReportResponse;
import com.donggree.graduation.internal.presentation.swagger.GraduationReportApi;
import com.donggree.user.UserLookupService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 학업 리포트(졸업 판정) API. 동국대 학생(SUPER_ADMIN 포함)만 쓰며, 교직원·외부인은 403(USER403_2)이다. */
@RestController
@RequestMapping("/api/reports")
@RequiredArgsConstructor
public class GraduationReportController implements GraduationReportApi {

    private final GraduationQueryService graduationQueryService;
    private final UserLookupService userLookupService;

    @Override
    @GetMapping("/summary")
    public ApiResponse<GraduationReportResponse> getReport(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, GraduationReportResponse.from(graduationQueryService.getReport(memberId)));
    }

    @Override
    @GetMapping
    public ApiResponse<AreaDetailResponse> getAreaDetail(
            @LoginMemberId Long memberId, @RequestParam CourseType courseType) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                AreaDetailResponse.from(graduationQueryService.getAreaDetail(memberId, courseType)));
    }
}
