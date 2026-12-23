package com.donggree.campus.internal.presentation.swagger;

import com.donggree.campus.internal.presentation.dto.CampusTodayResponse;
import com.donggree.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Campus", description = "오늘의 캠퍼스. 로그인 필요")
public interface CampusApi {

    @Operation(summary = "오늘의 캠퍼스", description = "날씨, 중앙도서관 열람실 빈자리, 식당별 오늘 메뉴, 다가오는 학사일정 10건을 반환한다.")
    ApiResponse<CampusTodayResponse> getToday();
}
