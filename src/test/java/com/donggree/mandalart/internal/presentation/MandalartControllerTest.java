package com.donggree.mandalart.internal.presentation;

import static java.util.Collections.nCopies;
import static org.mockito.Mockito.*;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.mandalart.internal.application.*;
import com.donggree.mandalart.internal.application.command.SaveMandalart;
import com.donggree.mandalart.internal.application.readmodel.MandalartReadModel;
import com.donggree.mandalart.internal.domain.Plan;
import com.donggree.user.MemberProfile;
import com.donggree.user.UserLookupService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class MandalartControllerTest extends RestDocsSupport {
    private static final String PATH = "/api/mandalart/2027";
    private final MandalartQueryService query = mock(MandalartQueryService.class);
    private final MandalartCommandService command = mock(MandalartCommandService.class);
    private final Plan plan = new Plan("pink", "hand", nCopies(8, nCopies(9, "독서")), nCopies(64, false));
    private final MandalartReadModel model = new MandalartReadModel(0L, plan);

    @Override
    protected Object initController() {
        var members = mock(UserLookupService.class);
        when(members.findProfiles(List.of(5L))).thenReturn(Map.of(5L, new MemberProfile(5L, "회원", null, false)));
        return new MandalartController(query, command, members);
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @BeforeEach
    void login() {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(5L, null, List.of()));
    }

    @AfterEach
    void logout() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 본인_조회() throws Exception {
        when(query.find(5L)).thenReturn(Optional.of(model));
        mockMvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.goals[7][8]").value("독서"))
                .andExpect(jsonPath("$.result.memberId").doesNotExist())
                .andDo(document("mandalart-get"));
    }

    @Test
    void 본인_저장() throws Exception {
        when(command.save(5L, new SaveMandalart(null, plan))).thenReturn(model);
        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(new ObjectMapper().writeValueAsBytes(plan)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.version").value(0))
                .andDo(document("mandalart-save"));
        verify(command).save(5L, new SaveMandalart(null, plan));
    }

    @Test
    void 잘못된_입력은_저장하지_않는다() throws Exception {
        for (String body : List.of(
                "{}",
                "{\"goals\":[null]}",
                new ObjectMapper().writeValueAsString(plan).replace("pink", "bad"))) {
            mockMvc.perform(put(PATH).contentType(MediaType.APPLICATION_JSON).content(body))
                    .andExpect(status().isBadRequest());
        }
        verifyNoInteractions(command);
    }
}
