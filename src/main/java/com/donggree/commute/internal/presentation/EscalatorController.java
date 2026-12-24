package com.donggree.commute.internal.presentation;

import com.donggree.commute.internal.application.EscalatorService;
import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.presentation.dto.EscalatorListResponse;
import com.donggree.commute.internal.presentation.dto.EscalatorReportRequest;
import com.donggree.commute.internal.presentation.swagger.EscalatorApi;
import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 등굣길 에스컬레이터 API. 로그인 필요. 출시 전에는 기능 플래그(app.features.commute)를 켠 곳에서만 열린다. */
@RestController
@ConditionalOnProperty(prefix = "app.features", name = "commute", havingValue = "true")
@RequestMapping("/api/commute/escalators")
@RequiredArgsConstructor
public class EscalatorController implements EscalatorApi {

    private final EscalatorService escalatorService;

    @Override
    @GetMapping
    public ApiResponse<EscalatorListResponse> getEscalators(@LoginMemberId Long memberId) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK, EscalatorListResponse.from(escalatorService.getEscalators(memberId)));
    }

    @Override
    @PutMapping("/{escalator}/report")
    public ApiResponse<EscalatorListResponse> report(
            @LoginMemberId Long memberId,
            @PathVariable Escalator escalator,
            @Valid @RequestBody EscalatorReportRequest request) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                EscalatorListResponse.from(escalatorService.report(memberId, escalator, request.stopped())));
    }
}
