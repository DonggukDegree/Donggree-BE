package com.donggree.place.internal.presentation.swagger;

import com.donggree.global.apiPayload.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "PlaceBookmark", description = "동글맵 장소 북마크. 로그인 회원 누구나 쓰고 본인 것만 본다")
public interface PlaceBookmarkApi {

    @Operation(summary = "내 북마크 장소 ID 조회", description = "최근 북마크한 순. 숨긴 장소는 빠진다.")
    @ApiResponses({@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "조회 성공")})
    ApiResponse<List<Long>> getBookmarks(Long memberId);

    @Operation(summary = "장소 북마크", description = "이미 북마크했으면 그대로 성공한다.")
    @ApiResponses({
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "북마크 성공"),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "404", description = "없거나 숨김 장소")
    })
    ApiResponse<Void> addBookmark(Long memberId, @Parameter(description = "장소 ID") Long placeId);

    @Operation(summary = "장소 북마크 해제", description = "북마크하지 않았어도 그대로 성공한다.")
    @ApiResponses({@io.swagger.v3.oas.annotations.responses.ApiResponse(responseCode = "200", description = "해제 성공")})
    ApiResponse<Void> removeBookmark(Long memberId, @Parameter(description = "장소 ID") Long placeId);
}
