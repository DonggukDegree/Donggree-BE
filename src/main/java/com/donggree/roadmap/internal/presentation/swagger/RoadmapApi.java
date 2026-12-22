package com.donggree.roadmap.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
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

    @Operation(summary = "학기별 추천 과목 조회", description = "같은 학과 학생들이 같은 순서의 학기에 많이 들은 과목을 조회한다.")
    ApiResponse<RoadmapRecommendationResponse> getRecommendations(@Parameter(hidden = true) Long memberId);
}
