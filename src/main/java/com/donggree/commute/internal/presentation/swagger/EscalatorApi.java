package com.donggree.commute.internal.presentation.swagger;

import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.presentation.dto.EscalatorListResponse;
import com.donggree.commute.internal.presentation.dto.EscalatorReportRequest;
import com.donggree.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Commute", description = "등굣길 에스컬레이터 상태와 제보. 조회는 로그인 회원, 제보는 인증 학생과 승인된 교직원")
public interface EscalatorApi {

    @Operation(summary = "에스컬레이터 상태", description = "최근 3시간 제보가 있으면 제보를, 없으면 서울교통공사 데이터를 따른다.")
    ApiResponse<EscalatorListResponse> getEscalators(Long memberId);

    @Operation(summary = "에스컬레이터 상태 제보", description = "회원마다 한 곳에 가장 최근 제보 하나만 남고, 바뀐 전체 상태를 반환한다.")
    ApiResponse<EscalatorListResponse> report(Long memberId, Escalator escalator, EscalatorReportRequest request);
}
