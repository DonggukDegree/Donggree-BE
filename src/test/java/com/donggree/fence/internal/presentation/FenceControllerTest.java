package com.donggree.fence.internal.presentation;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.payload.PayloadDocumentation.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.donggree.fence.internal.application.*;
import com.donggree.fence.internal.application.command.FenceCompletionCommand;
import com.donggree.fence.internal.application.readmodel.*;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;
import org.springframework.http.MediaType;
import org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders;
import org.springframework.restdocs.payload.FieldDescriptor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class FenceControllerTest extends RestDocsSupport {
    final FencePuzzleService puzzles = Mockito.mock(FencePuzzleService.class);
    final FenceCommandService commands = Mockito.mock(FenceCommandService.class);
    final FenceQueryService queries = Mockito.mock(FenceQueryService.class);
    final String state = "0".repeat(60);

    @Override
    protected Object initController() {
        return new FenceController(puzzles, commands, queries);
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

    static List<FieldDescriptor> envelope() {
        return List.of(
                fieldWithPath("isSuccess").description("성공 여부"),
                fieldWithPath("code").description("응답 코드"),
                fieldWithPath("message").description("응답 메시지"));
    }

    static List<FieldDescriptor> statistics(String prefix) {
        return List.of(
                fieldWithPath(prefix + "currentStreak").description("하루 한 판 이상 완성한 날이 이어진 일수. 어제·오늘 모두 없으면 0"),
                fieldWithPath(prefix + "totalSolved").description("완성한 판 수"),
                fieldWithPath(prefix + "records[].size").description("판 크기 5 / 7 / 10"),
                fieldWithPath(prefix + "records[].bestSeconds")
                        .optional()
                        .description("힌트 없이 완성한 판의 가장 빠른 풀이 초. 없으면 null"),
                fieldWithPath(prefix + "records[].topPercent")
                        .optional()
                        .description("같은 크기 기록 보유 회원 중 상위 퍼센트(1~100). 기록이 없거나 보유자가 5명 미만이면 null"),
                fieldWithPath(prefix + "solvedToday").description("오늘(한국 날짜) 한 판 이상 완성했는지. 오늘 10P 적립 여부와 같다"));
    }

    static List<FieldDescriptor> concat(List<FieldDescriptor> a, List<FieldDescriptor> b) {
        var all = new ArrayList<>(a);
        all.addAll(b);
        return all;
    }

    FenceStatisticsReadModel stats() {
        return new FenceStatisticsReadModel(3, 12, 41, 118, null, true, 12, 40, null);
    }

    @Test
    void 판_발급은_숫자와_암호화된_토큰만_돌려준다() throws Exception {
        var clues = new ArrayList<Integer>(Collections.nCopies(25, null));
        clues.set(0, 3);
        clues.set(6, 2);
        given(puzzles.issue(5)).willReturn(new FencePuzzleReadModel(5, clues, "eyJ...암호화된 판", 3));
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/puzzles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"size\":5}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.clues.length()").value(25))
                .andExpect(jsonPath("$.result.solution").doesNotExist())
                .andDo(document(
                        "fence-puzzle",
                        requestFields(fieldWithPath("size").description("판 크기 5 / 7 / 10")),
                        responseFields(concat(
                                envelope(),
                                List.of(
                                        fieldWithPath("result.size").description("판 크기"),
                                        subsectionWithPath("result.clues")
                                                .description("칸마다 0~3, 빈칸 null. 행 우선 size×size개"),
                                        fieldWithPath("result.token")
                                                .description("정답을 암호화한 판 토큰. 힌트·완성 요청에 그대로 보낸다. 24시간 유효"),
                                        fieldWithPath("result.maxHints").description("판당 힌트 수(3)"))))));
    }

    @Test
    void 판_크기가_없으면_검증_오류다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/puzzles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 힌트는_변_하나와_종류를_돌려준다() throws Exception {
        given(puzzles.hint(any())).willReturn(new FenceHintReadModel(17, "FENCE", 1, 2));
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/hints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"eyJ...\",\"state\":\"" + state + "\"}"))
                .andExpect(status().isOk())
                .andDo(document(
                        "fence-hint",
                        requestFields(
                                fieldWithPath("token").description("판 발급 토큰"),
                                fieldWithPath("state")
                                        .description(
                                                "변마다 0 미정, 1 울타리, 2 X. 가로변(행 0..n × 열 0..n-1) 다음 세로변(행 0..n-1 × 열 0..n), 길이 2n(n+1)")),
                        responseFields(concat(
                                envelope(),
                                List.of(
                                        fieldWithPath("result.edge").description("변 번호(state와 같은 순서)"),
                                        fieldWithPath("result.kind")
                                                .description("WRONG 틀린 표시 / FENCE 울타리 자리 / CROSS 울타리가 없는 자리"),
                                        fieldWithPath("result.hintsUsed").description("이 판에서 쓴 힌트 수"),
                                        fieldWithPath("result.hintsRemaining").description("남은 힌트 수"))))));
    }

    @Test
    void 상태_형식이_다르면_검증_오류다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/hints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"t\",\"state\":\"01a\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void 완성은_제출한_시간과_통계를_돌려준다() throws Exception {
        given(commands.complete(1L, new FenceCompletionCommand("eyJ...", state, 41)))
                .willReturn(new FenceCompletionReadModel(5, 41, 0, true, LocalDate.of(2026, 11, 28), stats()));
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"eyJ...\",\"state\":\"" + state + "\",\"elapsedSeconds\":41}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.elapsedSeconds").value(41))
                .andExpect(jsonPath("$.result.statistics.records.length()").value(3))
                .andDo(document(
                        "fence-completion",
                        requestFields(
                                fieldWithPath("token").description("판 발급 토큰"),
                                fieldWithPath("state").description("완성한 판 상태. 판정에는 울타리(1)만 쓴다"),
                                fieldWithPath("elapsedSeconds")
                                        .optional()
                                        .description("판을 받은 시점부터 완성까지의 초. 생략하면 서버 경과 시간 적용")),
                        responseFields(concat(
                                concat(
                                        envelope(),
                                        List.of(
                                                fieldWithPath("result.size").description("판 크기"),
                                                fieldWithPath("result.elapsedSeconds")
                                                        .description("서버가 기록에 적용한 풀이 시간(초)"),
                                                fieldWithPath("result.hintsUsed")
                                                        .description("이 판에서 쓴 힌트 수"),
                                                fieldWithPath("result.newRecord")
                                                        .description("이 크기의 최고 기록을 세웠는지(힌트 없이 푼 판만)"),
                                                fieldWithPath("result.solvedDate")
                                                        .description("한국 날짜. 적립 확인 targetId(yyyyMMdd)에 쓴다"))),
                                statistics("result.statistics.")))));
    }

    @Test
    void 양수가_아닌_풀이_시간은_검증_오류다() throws Exception {
        mockMvc.perform(RestDocumentationRequestBuilders.post("/api/games/fence/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"eyJ...\",\"state\":\"" + state + "\",\"elapsedSeconds\":0}"))
                .andExpect(status().isBadRequest());
        Mockito.verifyNoInteractions(commands);
    }

    @Test
    void 통계는_스트릭_완료수_크기별_기록이다() throws Exception {
        given(queries.statistics(1L)).willReturn(stats());
        mockMvc.perform(RestDocumentationRequestBuilders.get("/api/games/fence/statistics"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.records[2].bestSeconds").doesNotExist())
                .andDo(document("fence-statistics", responseFields(concat(envelope(), statistics("result.")))));
    }
}
