package com.donggree.point.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.point.internal.application.PointQueryService;
import com.donggree.point.internal.presentation.dto.AdminMemberPointsResponse;
import com.donggree.point.internal.presentation.swagger.AdminPointApi;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 관리자 회원 상세의 포인트 API. 회원 상세(place 모듈)와 따로 두는 것은 point가 place 이벤트를 받으므로
 * place가 point를 부르면 순환 의존이 되기 때문이다.
 * 경로(/api/admin/**)는 SecurityConfig에서 ADMIN 이상으로 1차 방어하고, 클래스 단위 @PreAuthorize로 2차 방어한다.
 */
@RestController
@RequestMapping("/api/admin/members/{memberId}/points")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AdminPointController implements AdminPointApi {

    private final PointQueryService pointQueryService;

    @Override
    @GetMapping
    public ApiResponse<AdminMemberPointsResponse> getMemberPoints(@PathVariable Long memberId) {
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                AdminMemberPointsResponse.from(pointQueryService.getAdminMemberPoints(memberId)));
    }
}
