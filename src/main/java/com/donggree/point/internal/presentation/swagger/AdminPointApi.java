package com.donggree.point.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.point.internal.presentation.dto.AdminMemberPointsResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Admin Point", description = "관리자 회원 포인트 조회. ADMIN 이상")
public interface AdminPointApi {

    @Operation(
            summary = "회원 포인트",
            description =
                    "총 포인트(회수 제외)와 최근 적립 내역 최신순 10개(회수 포함, revoked 표시)를 반환한다. " + "회원 존재는 확인하지 않으며 내역이 없으면 0과 빈 목록이다.")
    ApiResponse<AdminMemberPointsResponse> getMemberPoints(@Parameter(description = "회원 ID") Long memberId);
}
