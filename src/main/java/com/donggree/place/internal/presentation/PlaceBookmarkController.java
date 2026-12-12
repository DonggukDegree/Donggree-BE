package com.donggree.place.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.place.internal.application.PlaceBookmarkService;
import com.donggree.place.internal.presentation.swagger.PlaceBookmarkApi;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 동글맵 장소 북마크 API. 모두 로그인이 필요하고 본인 북마크만 다룬다(SecurityConfig). */
@RestController
@RequestMapping("/api/places")
@RequiredArgsConstructor
public class PlaceBookmarkController implements PlaceBookmarkApi {

    private final PlaceBookmarkService bookmarkService;

    /** 내가 북마크한 장소 ID(최근 북마크한 순). 지도 목록 팝업은 이미 받은 장소 목록에서 이 ID로 고른다. */
    @Override
    @GetMapping("/bookmarks")
    public ApiResponse<List<Long>> getBookmarks(@LoginMemberId Long memberId) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, bookmarkService.getBookmarkedPlaceIds(memberId));
    }

    @Override
    @PutMapping("/{placeId}/bookmark")
    public ApiResponse<Void> addBookmark(@LoginMemberId Long memberId, @PathVariable Long placeId) {
        bookmarkService.add(memberId, placeId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @Override
    @DeleteMapping("/{placeId}/bookmark")
    public ApiResponse<Void> removeBookmark(@LoginMemberId Long memberId, @PathVariable Long placeId) {
        bookmarkService.remove(memberId, placeId);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }
}
