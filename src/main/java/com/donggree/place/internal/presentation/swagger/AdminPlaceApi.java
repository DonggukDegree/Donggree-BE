package com.donggree.place.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.place.internal.application.admin.AdminReportModels.PlaceDetail;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Admin Place", description = "관리자 동글맵 장소 상세·숨김·숨김 해제. ADMIN 이상")
public interface AdminPlaceApi {

    @Operation(
            summary = "장소 상세",
            description = "숨긴 장소도 조회한다. 현재 정보·좌표·등록자, 리뷰 수(작성자 삭제 제외, 숨김 포함)·숨긴 리뷰 수·보이는 리뷰 평균 별점, "
                    + "처리 대기·전체 신고 수, 최근 수정 이력(최대 20건, 최신순)과 이 장소의 신고 전체(최신순)를 반환한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "관리자 아님"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장소(PLACE404_1)")
    })
    ApiResponse<PlaceDetail> getPlace(@Parameter(description = "장소 ID") Long placeId);

    @Operation(summary = "장소 숨김", description = "장소를 지도·상세에서 숨기고(404 처리) 그 장소의 처리 대기 신고를 처리 완료로 바꾼다. 이미 숨긴 장소도 성공.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "숨김 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "관리자 아님"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장소")
    })
    ApiResponse<Void> hidePlace(@Parameter(description = "장소 ID") Long placeId);

    @Operation(summary = "장소 숨김 해제", description = "숨긴 장소를 다시 지도에 보이게 하고 그 장소의 처리 대기 신고를 기각한다. 이미 보이는 장소도 성공.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "숨김 해제 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "403", description = "관리자 아님"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장소")
    })
    ApiResponse<Void> unhidePlace(@Parameter(description = "장소 ID") Long placeId);

    @Operation(
            summary = "장소 수정 되돌리기",
            description = "수정 이력 한 건의 수정 전 값으로 영업시간·설명·메뉴·태그를 되돌린다. 되돌린 것도 관리자 수정으로 이력에 남는다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "되돌리기 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없는 장소·수정 이력")
    })
    ApiResponse<Void> revertEdit(
            Long adminId,
            @Parameter(description = "장소 ID") Long placeId,
            @Parameter(description = "수정 이력 ID") Long historyId);
}
