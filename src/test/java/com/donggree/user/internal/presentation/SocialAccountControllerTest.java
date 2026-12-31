package com.donggree.user.internal.presentation;

import static com.donggree.user.internal.domain.enums.SocialProvider.*;
import static org.mockito.Mockito.*;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.FeatureFlags;
import com.donggree.global.handler.GeneralExceptionAdvice;
import com.donggree.global.support.RestDocsSupport;
import com.donggree.user.internal.application.SocialAccountService;
import com.donggree.user.internal.application.exception.AuthErrorCode;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.infrastructure.OAuthSuccessHandler;
import com.donggree.user.internal.infrastructure.SocialFlow;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

class SocialAccountControllerTest extends RestDocsSupport {
    private final SocialAccountService accounts = mock(SocialAccountService.class);
    private final OAuthSuccessHandler sessions = mock(OAuthSuccessHandler.class);
    private final MockHttpSession session = new MockHttpSession();
    private final SocialIdentity candidate = new SocialIdentity(GOOGLE, "external-id", null);

    @Override
    protected Object initController() {
        return new SocialAccountController(
                accounts, sessions, new FeatureFlags(Map.of("social-writes", true, "google-login", true)));
    }

    @Override
    protected Object[] controllerAdvices() {
        return new Object[] {new GeneralExceptionAdvice()};
    }

    @AfterEach
    void cleanup() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void 본인_연결목록과_재인증_시작() throws Exception {
        SecurityContextHolder.getContext()
                .setAuthentication(new UsernamePasswordAuthenticationToken(7L, null, List.of()));
        when(accounts.providers(7L)).thenReturn(List.of(KAKAO));
        mockMvc.perform(get("/api/users/me/social-accounts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result[0]").value("KAKAO"))
                .andDo(document("social-accounts"));
        mockMvc.perform(post("/api/users/me/social-accounts/start")
                        .session(session)
                        .contentType("application/json")
                        .content("{\"target\":\"GOOGLE\",\"verifyWith\":\"KAKAO\",\"removal\":false}"))
                .andExpect(status().isOk())
                .andDo(document("social-start"));
    }

    @Test
    void 프로필의_기존_수단_확인_후에만_네이버_인증_계속을_알린다() throws Exception {
        var started = SocialFlow.manage(7L, NAVER, KAKAO, null);
        started.save(session);
        mockMvc.perform(get("/auth/social/status").session(session)).andExpect(status().isConflict());

        var verified = started.authenticated(new SocialIdentity(KAKAO, "id", null), 7L);
        verified.save(session);
        mockMvc.perform(get("/auth/social/status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.awaitingNaverLink").value(true))
                .andExpect(jsonPath("$.result.target").value("NAVER"));
        mockMvc.perform(post("/auth/social/confirm").session(session).header("X-Social-Version", verified.version()))
                .andExpect(status().isConflict());
        verifyNoInteractions(accounts, sessions);
    }

    @Test
    void 기존_회원_연결과_확인() throws Exception {
        var pending = SocialFlow.signup(candidate);
        pending.save(session);
        mockMvc.perform(get("/auth/social/status").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.target").value("GOOGLE"))
                .andExpect(jsonPath("$.result.awaitingNaverLink").value(false))
                .andExpect(jsonPath("$.result.subject").doesNotExist())
                .andDo(document("social-status"));
        mockMvc.perform(post("/auth/social/link")
                        .session(session)
                        .contentType("application/json")
                        .content("{\"verifyWith\":\"KAKAO\",\"version\":\"" + pending.version() + "\"}"))
                .andExpect(status().isOk())
                .andDo(document("social-link"));
        var ready = SocialFlow.current(session).authenticated(new SocialIdentity(KAKAO, "id", null), 7L);
        ready.save(session);
        mockMvc.perform(post("/auth/social/confirm").session(session).header("X-Social-Version", ready.version()))
                .andExpect(status().isOk())
                .andDo(document("social-confirm"));
        verify(accounts).confirm(7L, ready.proof(), GOOGLE, candidate, null);
    }

    @Test
    void 취소는_계정에_변경을_남기지_않는다() throws Exception {
        var pending = SocialFlow.signup(candidate);
        pending.save(session);
        mockMvc.perform(post("/auth/social/cancel").session(session).header("X-Social-Version", pending.version()))
                .andExpect(status().isOk())
                .andDo(document("social-cancel"));
        verifyNoInteractions(accounts, sessions);
    }

    @Test
    void 가입_정보를_제출할_때_회원_저장() throws Exception {
        var pending = SocialFlow.signup(candidate);
        pending.save(session);
        mockMvc.perform(post("/auth/social/signup")
                        .session(session)
                        .header("X-Social-Version", pending.version())
                        .contentType("application/json")
                        .content("{\"memberType\":\"EXTERNAL\",\"name\":\"테스트\"}"))
                .andExpect(status().isOk())
                .andDo(document("social-signup"));
        verify(accounts).signup(eq(candidate), any(), eq(false));
    }

    @Test
    void 중복_안내에서는_로그인하지_않고_같은_가입_세션으로_별도_가입을_선택할_수_있다() throws Exception {
        var pending = SocialFlow.signup(candidate);
        pending.save(session);
        when(accounts.signup(eq(candidate), any(), eq(false)))
                .thenThrow(new GeneralException(AuthErrorCode.SIGNUP_MATCH));
        String body = "{\"memberType\":\"STUDENT\",\"studentId\":\"2026123456\",\"name\":\"테스트\"}";
        mockMvc.perform(post("/auth/social/signup")
                        .session(session)
                        .header("X-Social-Version", pending.version())
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH409_3"))
                .andExpect(jsonPath("$.result").doesNotExist());
        verifyNoInteractions(sessions);
        mockMvc.perform(post("/auth/social/signup")
                        .session(session)
                        .param("createSeparate", "true")
                        .header("X-Social-Version", pending.version())
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isOk());
        verify(accounts).signup(eq(candidate), any(), eq(true));
        mockMvc.perform(post("/auth/social/signup")
                        .session(session)
                        .param("createSeparate", "true")
                        .header("X-Social-Version", pending.version())
                        .contentType("application/json")
                        .content(body))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AUTH409_2"));
    }
}
