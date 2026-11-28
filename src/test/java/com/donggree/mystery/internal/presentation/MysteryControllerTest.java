package com.donggree.mystery.internal.presentation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.mystery.internal.application.*;
import com.donggree.mystery.internal.application.readmodel.MysteryTodayReadModel;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class MysteryControllerTest extends RestDocsSupport {
    final MysteryQueryService queries = Mockito.mock(MysteryQueryService.class);
    final MysteryCommandService commands = Mockito.mock(MysteryCommandService.class);
    final MysteryGuestService guests = Mockito.mock(MysteryGuestService.class);

    @Override
    protected Object initController() {
        return new MysteryController(queries, commands, guests);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(1L, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    private MysteryTodayReadModel view() {
        var options = java.util.stream.IntStream.range(0, 6)
                .mapToObj(i -> new MysteryTodayReadModel.Option("O" + i, "후보" + i))
                .toList();
        return new MysteryTodayReadModel(
                LocalDate.of(2026, 11, 19),
                Instant.parse("2026-11-19T15:00:00Z"),
                "NOT_STARTED",
                options,
                options,
                options,
                List.of(),
                new MysteryTodayReadModel.Statistics(0, 0, 0, null, 0, "BRONZE"),
                null);
    }

    @Test
    void 오늘조회는_정답과_내부후보를_노출하지_않는다() throws Exception {
        given(queries.today(1L)).willReturn(view());
        var result = mockMvc.perform(RestDocumentationRequestBuilders.get("/api/games/mystery/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.answer").doesNotExist())
                .andExpect(jsonPath("$.result.options.departments.length()").value(6))
                .andDo(
                        document(
                                "mystery-today",
                                responseFields(
                                        fieldWithPath("isSuccess").description("성공 여부"),
                                        fieldWithPath("code").description("응답 코드"),
                                        fieldWithPath("message").description("응답 메시지"),
                                        fieldWithPath("result.gameDate").description("한국 표준시 게임 날짜"),
                                        fieldWithPath("result.nextResetAt").description("다음 자정 UTC 시각"),
                                        fieldWithPath("result.title").description("게임명"),
                                        fieldWithPath("result.subtitle").description("사건명"),
                                        fieldWithPath("result.maxAttempts").description("최대 10회"),
                                        fieldWithPath("result.status")
                                                .description("NOT_STARTED / IN_PROGRESS / WON / LOST"),
                                        subsectionWithPath("result.options")
                                                .description("departments/buildings/methods 각각 고정 순서 6개, id/label"),
                                        subsectionWithPath("result.attempts")
                                                .description(
                                                        "오늘 제출 내역: number, guess(departmentId/buildingId/methodId), correct, clueText, clueCategory. 개별 정오·일치 개수 없음"),
                                        subsectionWithPath("result.statistics")
                                                .description(
                                                        "이번 연속 참여 기간의 completedGames, wonGames, successRate(%), averageAttempts(종료판 전체 평균·없으면 null), currentStreak, tier"))))
                .andReturn();
        assertThat(result.getResponse().getContentAsString())
                .doesNotContain("remainingDepartment", "case_data", "requestId");
    }

    @Test
    void 추리를_제출한다() throws Exception {
        given(commands.submit(eq(1L), any())).willReturn(view());
        mockMvc.perform(
                        RestDocumentationRequestBuilders.post("/api/games/mystery/today/guesses")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"gameDate\":\"2026-11-19\",\"requestId\":\"00000000-0000-0000-0000-000000000001\",\"departmentId\":\"D1\",\"buildingId\":\"B1\",\"methodId\":\"M1\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "mystery-guess",
                        requestFields(
                                fieldWithPath("gameDate").description("화면이 조회한 게임 날짜, 자정 이후 이전 날짜 제출은 409"),
                                fieldWithPath("requestId").description("UUID 멱등 요청 번호, 응답 유실 시 같은 본문으로 재사용"),
                                fieldWithPath("departmentId").description("오늘의 학과 ID"),
                                fieldWithPath("buildingId").description("오늘의 장소 ID"),
                                fieldWithPath("methodId").description("오늘의 수단 ID"))));
    }

    @Test
    void 불완전한_추리는_400이다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/mystery/today/guesses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    private com.donggree.mystery.internal.application.readmodel.MysteryGuestReadModel guestView() {
        var v = view();
        var guest = new MysteryTodayReadModel(
                v.gameDate(),
                v.nextResetAt(),
                "IN_PROGRESS",
                v.departments(),
                v.buildings(),
                v.methods(),
                List.of(new MysteryTodayReadModel.Attempt(
                        1,
                        new MysteryTodayReadModel.Guess("O0", "O1", "O2"),
                        false,
                        "범인은 공과대학 소속이 아니에요.",
                        "DEPARTMENT")),
                null,
                null);
        return new com.donggree.mystery.internal.application.readmodel.MysteryGuestReadModel(guest, "eyJ...진행 토큰");
    }

    @Test
    void 비회원_오늘조회는_통계없이_진행토큰을_돌려준다() throws Exception {
        SecurityContextHolder.clearContext();
        given(guests.today(isNull())).willReturn(guestView());
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/mystery/guest/today")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.today.statistics").doesNotExist())
                .andExpect(jsonPath("$.result.progressToken").isNotEmpty())
                .andDo(document(
                        "mystery-guest-today",
                        requestFields(fieldWithPath("progressToken")
                                .type(org.springframework.restdocs.payload.JsonFieldType.STRING)
                                .optional()
                                .description("브라우저에 보관한 이전 진행 토큰. 없거나 지난 날짜·위변조 토큰이면 새로 시작")),
                        responseFields(
                                fieldWithPath("isSuccess").description("성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                subsectionWithPath("result.today")
                                        .description("회원 오늘의 사건과 같은 형식. statistics 없음, 종료 시 answer 포함"),
                                fieldWithPath("result.progressToken")
                                        .description("다음 요청에 그대로 보낼 암호화된 진행. 서버는 저장하지 않는다"))));
    }

    @Test
    void 비회원_추리는_토큰으로_이어서_판정한다() throws Exception {
        SecurityContextHolder.clearContext();
        given(guests.submit(any())).willReturn(guestView());
        mockMvc.perform(
                        RestDocumentationRequestBuilders.post("/api/games/mystery/guest/guesses")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(
                                        "{\"gameDate\":\"2026-11-19\",\"progressToken\":\"eyJ...\",\"departmentId\":\"O0\",\"buildingId\":\"O1\",\"methodId\":\"O2\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "mystery-guest-guess",
                        requestFields(
                                fieldWithPath("gameDate").description("화면이 받은 게임 날짜. 서버 날짜와 다르면 409(MYSTERY409_1)"),
                                fieldWithPath("progressToken").optional().description("이전 진행 토큰. 첫 추리면 생략"),
                                fieldWithPath("departmentId").description("학과 후보 ID"),
                                fieldWithPath("buildingId").description("장소 후보 ID"),
                                fieldWithPath("methodId").description("수단 후보 ID")),
                        responseFields(
                                fieldWithPath("isSuccess").description("성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                subsectionWithPath("result.today").description("추리 반영 후 오늘의 사건(통계 없음)"),
                                fieldWithPath("result.progressToken").description("갱신된 진행 토큰"))));
    }
}
