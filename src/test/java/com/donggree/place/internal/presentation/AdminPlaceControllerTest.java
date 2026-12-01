package com.donggree.place.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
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
import com.donggree.place.internal.application.AdminPlaceCommandService;
import com.donggree.place.internal.application.admin.AdminReportModels.EditHistoryItem;
import com.donggree.place.internal.application.admin.AdminReportModels.InfoSnapshot;
import com.donggree.place.internal.application.admin.AdminReportModels.PlaceDetail;
import com.donggree.place.internal.application.admin.AdminReportModels.PlaceSnapshot;
import com.donggree.place.internal.application.admin.AdminReportQueryService;
import com.donggree.place.internal.application.exception.PlaceErrorCode;
import com.donggree.place.internal.domain.MenuItem;
import com.donggree.place.internal.domain.enums.PlaceCategory;
import com.donggree.place.internal.domain.enums.PlaceStatus;
import com.donggree.place.internal.domain.enums.PlaceSubCategory;
import com.donggree.place.internal.domain.enums.PlaceTag;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.restdocs.payload.JsonFieldType;

class AdminPlaceControllerTest extends RestDocsSupport {

    private final AdminPlaceCommandService adminPlaceCommandService = Mockito.mock(AdminPlaceCommandService.class);
    private final AdminReportQueryService adminReportQueryService = Mockito.mock(AdminReportQueryService.class);

    @Override
    protected Object initController() {
        return new AdminPlaceController(adminPlaceCommandService, adminReportQueryService);
    }

    @Test
    void 관리자가_숨긴_장소도_상세에서_모든_정보와_리뷰_신고_집계를_본다() throws Exception {
        var at = AdminReportControllerTest.AT;
        InfoSnapshot before =
                new InfoSnapshot("평일 11:00-21:00", "정문 맞은편", List.of(new MenuItem("짜장면", 7000)), List.of());
        InfoSnapshot after = new InfoSnapshot("광고 문구", "정문 맞은편", List.of(), List.of(PlaceTag.GENUINE));
        given(adminReportQueryService.getPlace(10L))
                .willReturn(new PlaceDetail(
                        new PlaceSnapshot(
                                10L,
                                "동국반점",
                                PlaceCategory.RESTAURANT,
                                PlaceSubCategory.CHINESE,
                                PlaceStatus.HIDDEN,
                                "광고 문구",
                                "정문 맞은편",
                                List.of(new MenuItem("짜장면", 7000, true)),
                                List.of(PlaceTag.GENUINE),
                                at.minusDays(10),
                                at.minusDays(1)),
                        37.5590,
                        126.9990,
                        AdminReportControllerTest.REPORTER,
                        3,
                        1,
                        4.5,
                        1,
                        2,
                        List.of(new EditHistoryItem(
                                5L, AdminReportControllerTest.AUTHOR, at.minusDays(1), before, after)),
                        List.of(AdminReportControllerTest.placeItem())));

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/admin/places/{placeId}", 10L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.place.status").value("HIDDEN"))
                .andExpect(jsonPath("$.result.latitude").value(37.559))
                .andExpect(jsonPath("$.result.averageRating").value(4.5))
                .andExpect(jsonPath("$.result.totalReportCount").value(2))
                .andDo(document(
                        "admin-place-detail",
                        pathParameters(parameterWithName("placeId").description("장소 ID")),
                        responseFields(
                                        fieldWithPath("isSuccess").description("요청 성공 여부"),
                                        fieldWithPath("code").description("응답 코드"),
                                        fieldWithPath("message").description("응답 메시지"),
                                        fieldWithPath("result.place").description("장소 현재 정보(장소 신고 상세의 place와 같은 모양)"),
                                        fieldWithPath("result.place.id").description("장소 ID"),
                                        fieldWithPath("result.place.name").description("장소 이름"),
                                        fieldWithPath("result.place.category").description("카테고리 코드"),
                                        fieldWithPath("result.place.subCategory")
                                                .optional()
                                                .description("세부 카테고리 코드"),
                                        fieldWithPath("result.place.status").description("VISIBLE·HIDDEN"),
                                        fieldWithPath("result.place.businessHours")
                                                .optional()
                                                .description("영업시간"),
                                        fieldWithPath("result.place.description")
                                                .optional()
                                                .description("설명"),
                                        fieldWithPath("result.place.menus[]").description("메뉴"),
                                        fieldWithPath("result.place.menus[].name")
                                                .description("메뉴명"),
                                        fieldWithPath("result.place.menus[].price")
                                                .optional()
                                                .description("가격(원). null이면 가격 변동"),
                                        fieldWithPath("result.place.menus[].recommended")
                                                .description("추천 메뉴 여부"),
                                        fieldWithPath("result.place.tags[]").description("숨은 맛집 태그"),
                                        fieldWithPath("result.place.createdAt").description("등록 시각"),
                                        fieldWithPath("result.place.infoUpdatedAt")
                                                .optional()
                                                .description("마지막 정보 수정 시각"),
                                        fieldWithPath("result.latitude").description("위도"),
                                        fieldWithPath("result.longitude").description("경도"),
                                        fieldWithPath("result.registrant")
                                                .optional()
                                                .description("최초 등록자 회원 행. 탈퇴·연결이 끊기면 null"),
                                        fieldWithPath("result.reviewCount")
                                                .description("리뷰 수(작성자가 지운 리뷰 제외, 숨긴 리뷰 포함)"),
                                        fieldWithPath("result.hiddenReviewCount")
                                                .description("그중 숨긴 리뷰 수"),
                                        fieldWithPath("result.averageRating")
                                                .optional()
                                                .type(JsonFieldType.NUMBER)
                                                .description("사용자에게 보이는 리뷰(숨김·삭제 제외)의 소수 첫째 자리 평균. 없으면 null"),
                                        fieldWithPath("result.pendingReportCount")
                                                .description("처리 대기 신고 수"),
                                        fieldWithPath("result.totalReportCount").description("상태와 관계없는 신고 수"),
                                        fieldWithPath("result.editHistories[]").description("최근 수정 이력(최대 20건, 최신순)"),
                                        fieldWithPath("result.editHistories[].historyId")
                                                .description("수정 이력 ID(되돌리기에 사용)"),
                                        fieldWithPath("result.editHistories[].editor")
                                                .optional()
                                                .description("수정자 회원 행. 탈퇴 시 null"),
                                        fieldWithPath("result.editHistories[].editedAt")
                                                .description("수정 시각"),
                                        fieldWithPath("result.editHistories[].before")
                                                .description("수정 전 영업시간·설명·메뉴·태그"),
                                        fieldWithPath("result.editHistories[].after")
                                                .description("수정 후 값"),
                                        fieldWithPath("result.placeReports[]").description("이 장소의 신고 전체(최신순)"))
                                .andWithPrefix("result.registrant.", AdminReportControllerTest.memberFields())
                                .andWithPrefix(
                                        "result.editHistories[].editor.", AdminReportControllerTest.memberFields())
                                .andWithPrefix("result.editHistories[].before.", infoFields())
                                .andWithPrefix("result.editHistories[].after.", infoFields())
                                .andWithPrefix("result.placeReports[].", AdminReportControllerTest.placeItemFields())
                                .andWithPrefix(
                                        "result.placeReports[].reporter.", AdminReportControllerTest.memberFields())));
    }

    @Test
    void 없는_장소_상세는_404다() throws Exception {
        willThrow(new GeneralException(PlaceErrorCode.PLACE_NOT_FOUND))
                .given(adminReportQueryService)
                .getPlace(99L);

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/admin/places/{placeId}", 99L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLACE404_1"));
    }

    private static FieldDescriptor[] infoFields() {
        return new FieldDescriptor[] {
            fieldWithPath("businessHours").optional().description("영업시간"),
            fieldWithPath("description").optional().description("설명"),
            fieldWithPath("menus[]").description("메뉴"),
            fieldWithPath("menus[].name").optional().type(JsonFieldType.STRING).description("메뉴명"),
            fieldWithPath("menus[].price").optional().type(JsonFieldType.NUMBER).description("가격(원)"),
            fieldWithPath("menus[].recommended")
                    .optional()
                    .type(JsonFieldType.BOOLEAN)
                    .description("추천 메뉴 여부"),
            fieldWithPath("tags[]").description("숨은 맛집 태그")
        };
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @Test
    void 관리자가_장소를_숨긴다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/admin/places/{placeId}/hide", 1L))
                .andExpect(status().isOk())
                .andDo(document(
                        "admin-place-hide",
                        pathParameters(parameterWithName("placeId").description("장소 ID")),
                        responseFields(emptyResult())));

        then(adminPlaceCommandService).should().hide(1L);
    }

    @Test
    void 관리자가_장소_숨김을_해제한다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/admin/places/{placeId}/unhide", 1L))
                .andExpect(status().isOk())
                .andDo(document(
                        "admin-place-unhide",
                        pathParameters(parameterWithName("placeId").description("장소 ID")),
                        responseFields(emptyResult())));

        then(adminPlaceCommandService).should().show(1L);
    }

    @Test
    void 없는_장소는_404다() throws Exception {
        willThrow(new GeneralException(PlaceErrorCode.PLACE_NOT_FOUND))
                .given(adminPlaceCommandService)
                .hide(99L);

        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/admin/places/{placeId}/hide", 99L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLACE404_1"));
    }

    private static FieldDescriptor[] emptyResult() {
        return new FieldDescriptor[] {
            fieldWithPath("isSuccess").description("요청 성공 여부"),
            fieldWithPath("code").description("응답 코드"),
            fieldWithPath("message").description("응답 메시지"),
            fieldWithPath("result").optional().description("없음")
        };
    }
}
