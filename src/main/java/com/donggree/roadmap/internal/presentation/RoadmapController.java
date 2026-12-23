package com.donggree.roadmap.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.roadmap.internal.application.RoadmapCommandService;
import com.donggree.roadmap.internal.application.RoadmapQueryService;
import com.donggree.roadmap.internal.application.RoadmapRecommendationQueryService;
import com.donggree.roadmap.internal.presentation.dto.RoadmapDepartmentRequest;
import com.donggree.roadmap.internal.presentation.dto.RoadmapDepartmentsResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapRecommendationResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapSaveRequest;
import com.donggree.roadmap.internal.presentation.swagger.RoadmapApi;
import com.donggree.user.UserLookupService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 수강 로드맵 API. 본인 로드맵만 다루며, 학업 리포트와 같이 동국대 학생만 쓴다(그 외 403 USER403_2).
 * 출시 전에는 기능 플래그(app.features.roadmap)를 켠 곳에서만 열린다.
 */
@RestController
@ConditionalOnProperty(prefix = "app.features", name = "roadmap", havingValue = "true")
@RequestMapping("/api/roadmap")
@RequiredArgsConstructor
public class RoadmapController implements RoadmapApi {

    private final RoadmapQueryService queryService;
    private final RoadmapCommandService commandService;
    private final RoadmapRecommendationQueryService recommendationQueryService;
    private final UserLookupService userLookupService;

    @Override
    @GetMapping
    public ApiResponse<RoadmapResponse> getRoadmap(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, RoadmapResponse.from(queryService.getRoadmap(memberId)));
    }

    @Override
    @PutMapping
    public ApiResponse<RoadmapResponse> saveRoadmap(
            @LoginMemberId Long memberId, @Valid @RequestBody RoadmapSaveRequest request) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, RoadmapResponse.from(commandService.save(memberId, request.toPlan())));
    }

    @Override
    @GetMapping("/departments")
    public ApiResponse<RoadmapDepartmentsResponse> getDepartments(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, RoadmapDepartmentsResponse.from(queryService.getFreshmanDepartments(memberId)));
    }

    @Override
    @PutMapping("/department")
    public ApiResponse<RoadmapResponse> changeDepartment(
            @LoginMemberId Long memberId, @Valid @RequestBody RoadmapDepartmentRequest request) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                RoadmapResponse.from(
                        commandService.changeDepartment(memberId, request.departmentId(), request.track())));
    }

    @Override
    @GetMapping("/recommendations")
    public ApiResponse<RoadmapRecommendationResponse> getRecommendations(@LoginMemberId Long memberId) {
        userLookupService.requireDonggukStudent(memberId);
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                RoadmapRecommendationResponse.from(recommendationQueryService.getRecommendations(memberId)));
    }
}
