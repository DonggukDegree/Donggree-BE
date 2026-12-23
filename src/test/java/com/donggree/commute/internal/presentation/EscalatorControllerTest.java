package com.donggree.commute.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.put;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.requestFields;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.restdocs.request.RequestDocumentation.parameterWithName;
import static org.springframework.restdocs.request.RequestDocumentation.pathParameters;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.commute.internal.application.EscalatorService;
import com.donggree.commute.internal.application.exception.CommuteErrorCode;
import com.donggree.commute.internal.application.readmodel.EscalatorReadModel;
import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorStatus;
import com.donggree.commute.internal.domain.EscalatorStatus.Source;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.payload.JsonFieldType;
import org.springframework.restdocs.payload.ResponseFieldsSnippet;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class EscalatorControllerTest extends RestDocsSupport {

    private static final Long MEMBER_ID = 1L;
    private static final List<EscalatorReadModel> ESCALATORS = List.of(
            new EscalatorReadModel(
                    Escalator.CHUNGMURO_1,
                    new EscalatorStatus(false, Source.REPORT, 0, 1, LocalDateTime.of(2027, 3, 2, 8, 45)),
                    false),
            new EscalatorReadModel(
                    Escalator.DONGGUK_6,
                    new EscalatorStatus(true, Source.REPORT, 3, 1, LocalDateTime.of(2027, 3, 2, 8, 52)),
                    true));

    private final EscalatorService escalatorService = Mockito.mock(EscalatorService.class);

    @Override
    protected Object initController() {
        return new EscalatorController(escalatorService);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(MEMBER_ID, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 에스컬레이터_상태를_조회한다() throws Exception {
        given(escalatorService.getEscalators(MEMBER_ID)).willReturn(ESCALATORS);

        mockMvc.perform(get("/api/commute/escalators"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.escalators[1].id").value("DONGGUK_6"))
                .andExpect(jsonPath("$.result.escalators[1].stoppedCount").value(3))
                .andDo(document("escalator-list", response()));
    }

    @Test
    void 상태를_제보하고_바뀐_결과를_받는다() throws Exception {
        given(escalatorService.report(MEMBER_ID, Escalator.DONGGUK_6, true)).willReturn(ESCALATORS);

        mockMvc.perform(put("/api/commute/escalators/{escalator}/report", "DONGGUK_6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stopped\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.escalators[1].myReport").value(true))
                .andDo(document(
                        "escalator-report",
                        pathParameters(parameterWithName("escalator").description("CHUNGMURO_1 또는 DONGGUK_6")),
                        requestFields(fieldWithPath("stopped").description("멈췄으면 true, 운행 중이면 false")),
                        response()));
    }

    @Test
    void 상태를_고르지_않거나_인증하지_않으면_거절한다() throws Exception {
        mockMvc.perform(put("/api/commute/escalators/{escalator}/report", "DONGGUK_6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(escalatorService);

        given(escalatorService.report(MEMBER_ID, Escalator.DONGGUK_6, true))
                .willThrow(new GeneralException(CommuteErrorCode.REPORT_NOT_ALLOWED));
        mockMvc.perform(put("/api/commute/escalators/{escalator}/report", "DONGGUK_6")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"stopped\":true}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("COMMUTE403_1"));
    }

    private static ResponseFieldsSnippet response() {
        return responseFields(
                fieldWithPath("isSuccess").description("성공 여부"),
                fieldWithPath("code").description("응답 코드"),
                fieldWithPath("message").description("응답 메시지"),
                fieldWithPath("result.escalators[]").description("에스컬레이터 목록"),
                fieldWithPath("result.escalators[].id").description("CHUNGMURO_1 또는 DONGGUK_6"),
                fieldWithPath("result.escalators[].station").description("역 이름"),
                fieldWithPath("result.escalators[].exit").description("출구 번호"),
                fieldWithPath("result.escalators[].stopped")
                        .type(JsonFieldType.BOOLEAN)
                        .optional()
                        .description("멈췄으면 true, 운행 중이면 false, 알 수 없으면 null"),
                fieldWithPath("result.escalators[].source").description("REPORT(회원 제보), OFFICIAL(서울교통공사), NONE(정보 없음)"),
                fieldWithPath("result.escalators[].stoppedCount").description("최근 3시간에 멈췄다고 알려준 회원 수"),
                fieldWithPath("result.escalators[].runningCount").description("최근 3시간에 운행 중이라고 알려준 회원 수"),
                fieldWithPath("result.escalators[].updatedAt").description("마지막 제보 또는 공식 데이터를 받은 시각(한국 시간)"),
                fieldWithPath("result.escalators[].myReport")
                        .type(JsonFieldType.BOOLEAN)
                        .optional()
                        .description("내가 최근에 알려준 상태. 없으면 null"));
    }
}
