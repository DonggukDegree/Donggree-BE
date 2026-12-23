package com.donggree.roadmap.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapDepartmentRequest;
import com.donggree.roadmap.internal.presentation.dto.RoadmapDepartmentsResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapRecommendationResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapResponse;
import com.donggree.roadmap.internal.presentation.dto.RoadmapSaveRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Roadmap", description = "수강 로드맵")
public interface RoadmapApi {

    @Operation(summary = "수강 로드맵 조회", description = "저장한 수강 계획과 남은 졸업 요건, 계획을 반영한 판정 결과를 조회한다.")
    ApiResponse<RoadmapResponse> getRoadmap(@Parameter(hidden = true) Long memberId);

    @Operation(summary = "수강 로드맵 저장", description = "수강 계획 전체를 바꾸고 새 판정 결과를 돌려준다.")
    ApiResponse<RoadmapResponse> saveRoadmap(@Parameter(hidden = true) Long memberId, RoadmapSaveRequest request);

    @Operation(
            summary = "신입생 학과 선택지 조회",
            description =
                    "성적표가 없는 신입생의 입학년도와 졸업 요건이 있는 학과를 조회한다. 심화과정과 일반과정을 나누는 학과는 고를 수 있는 과정을 tracks로 준다. 그 밖의 학생은 409(ROADMAP409_1)다.")
    ApiResponse<RoadmapDepartmentsResponse> getDepartments(@Parameter(hidden = true) Long memberId);

    @Operation(
            summary = "신입생 학과 선택과 변경",
            description =
                    "학과와 과정을 저장하고 그 졸업 요건을 돌려준다. 과정을 나누는 학과면 tracks에 있는 과정 중 하나를 track으로 함께 보내고, 나누지 않는 학과면 track을 비운다. "
                            + "다른 학과나 과정으로 바꾸면 담은 과목을 모두 비운다. 고를 수 없는 학과면 400(ROADMAP400_2)이다.")
    ApiResponse<RoadmapResponse> changeDepartment(
            @Parameter(hidden = true) Long memberId, RoadmapDepartmentRequest request);

    @Operation(summary = "학기별 추천 과목 조회", description = "같은 학과 학생들이 같은 순서의 학기에 많이 들은 과목을 조회한다.")
    ApiResponse<RoadmapRecommendationResponse> getRecommendations(@Parameter(hidden = true) Long memberId);
}
