package com.donggree.campus.internal.presentation;

import com.donggree.campus.internal.application.CampusBoard;
import com.donggree.campus.internal.presentation.dto.CampusTodayResponse;
import com.donggree.campus.internal.presentation.swagger.CampusApi;
import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 오늘의 캠퍼스 API. 로그인 필요. 출시 전에는 기능 플래그(app.features.campus)를 켠 곳에서만 열린다. */
@RestController
@ConditionalOnProperty(prefix = "app.features", name = "campus", havingValue = "true")
@RequestMapping("/api/campus/today")
@RequiredArgsConstructor
public class CampusController implements CampusApi {

    private final CampusBoard board;

    @Override
    @GetMapping
    public ApiResponse<CampusTodayResponse> getToday() {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, CampusTodayResponse.from(board.read()));
    }
}
