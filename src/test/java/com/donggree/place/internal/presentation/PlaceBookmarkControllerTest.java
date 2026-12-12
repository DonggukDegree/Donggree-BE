package com.donggree.place.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.place.internal.application.PlaceBookmarkService;
import com.donggree.place.internal.application.exception.PlaceErrorCode;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class PlaceBookmarkControllerTest extends RestDocsSupport {

    private static final Long MEMBER_ID = 1L;

    private final PlaceBookmarkService bookmarkService = Mockito.mock(PlaceBookmarkService.class);

    @Override
    protected Object initController() {
        return new PlaceBookmarkController(bookmarkService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(MEMBER_ID, null, Collections.emptyList()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 북마크_목록을_조회하고_북마크하거나_해제한다() throws Exception {
        given(bookmarkService.getBookmarkedPlaceIds(MEMBER_ID)).willReturn(List.of(3L, 1L));

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/places/bookmarks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0]").value(3))
                .andDo(document(
                        "place-bookmarks",
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result[]").description("북마크한 장소 ID(최근 북마크한 순, 숨긴 장소 제외)"))));
        mockMvc.perform(RestDocumentationRequestBuilders.put("/api/places/{placeId}/bookmark", 1L))
                .andExpect(status().isOk())
                .andDo(document(
                        "place-bookmark-add",
                        pathParameters(parameterWithName("placeId").description("장소 ID"))));
        mockMvc.perform(RestDocumentationRequestBuilders.delete("/api/places/{placeId}/bookmark", 1L))
                .andExpect(status().isOk())
                .andDo(document(
                        "place-bookmark-remove",
                        pathParameters(parameterWithName("placeId").description("장소 ID"))));

        verify(bookmarkService).add(MEMBER_ID, 1L);
        verify(bookmarkService).remove(MEMBER_ID, 1L);
    }

    @Test
    void 없거나_숨긴_장소를_북마크하면_404다() throws Exception {
        willThrow(new GeneralException(PlaceErrorCode.PLACE_NOT_FOUND))
                .given(bookmarkService)
                .add(MEMBER_ID, 9L);

        mockMvc.perform(RestDocumentationRequestBuilders.put("/api/places/{placeId}/bookmark", 9L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLACE404_1"));
    }
}
