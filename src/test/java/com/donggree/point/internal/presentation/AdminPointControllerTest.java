package com.donggree.point.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.point.internal.application.PointQueryService;
import com.donggree.point.internal.application.readmodel.AdminMemberPointsReadModel;
import com.donggree.point.internal.application.readmodel.PointHistoryPageReadModel;
import com.donggree.point.internal.domain.PointReason;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;

class AdminPointControllerTest extends RestDocsSupport {

    private final PointQueryService queryService = Mockito.mock(PointQueryService.class);

    @Override
    protected Object initController() {
        return new AdminPointController(queryService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @Test
    void 관리자가_회원의_총_포인트와_최근_적립_내역을_본다() throws Exception {
        LocalDateTime at = LocalDateTime.of(2026, 11, 16, 12, 0);
        given(queryService.getAdminMemberPoints(7L))
                .willReturn(new AdminMemberPointsReadModel(
                        600,
                        List.of(
                                new PointHistoryPageReadModel.Item(41L, PointReason.PLACE_REVIEW, 100, false, at),
                                new PointHistoryPageReadModel.Item(
                                        39L, PointReason.PLACE_REGISTER, 500, true, at.minusDays(1)),
                                new PointHistoryPageReadModel.Item(
                                        35L, PointReason.GRADUATION_REPORT_FIRST_VIEW, 500, false, at.minusDays(2)))));

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/admin/members/{memberId}/points", 7L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalPoints").value(600))
                .andExpect(jsonPath("$.result.recentHistories[1].historyId").value(39))
                .andExpect(jsonPath("$.result.recentHistories[1].revoked").value(true))
                .andDo(document(
                        "admin-member-points",
                        pathParameters(parameterWithName("memberId").description("회원 ID")),
                        responseFields(
                                fieldWithPath("isSuccess").description("요청 성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.totalPoints").description("총 포인트(숨김으로 회수된 적립 제외)"),
                                fieldWithPath("result.recentHistories[]")
                                        .description("최근 적립 내역 최신순 최대 10개(회수 포함). 내 적립 내역과 같은 모양"),
                                fieldWithPath("result.recentHistories[].historyId")
                                        .description("적립 내역 ID"),
                                fieldWithPath("result.recentHistories[].reason").description("적립 사유"),
                                fieldWithPath("result.recentHistories[].amount").description("적립액"),
                                fieldWithPath("result.recentHistories[].revoked")
                                        .description("숨김으로 회수돼 합계에서 빠진 적립이면 true"),
                                fieldWithPath("result.recentHistories[].createdAt")
                                        .description("적립 시각"))));
    }

    @Test
    void 내역이_없는_회원은_0과_빈_목록이다() throws Exception {
        given(queryService.getAdminMemberPoints(99L)).willReturn(new AdminMemberPointsReadModel(0, List.of()));

        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/admin/members/{memberId}/points", 99L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalPoints").value(0))
                .andExpect(jsonPath("$.result.recentHistories").isEmpty());
    }
}
