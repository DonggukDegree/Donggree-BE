package com.donggree.user.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.donggree.global.auth.AccessRestriction;
import com.donggree.global.auth.JwtProperties;
import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.global.auth.MemberAccessGuard;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.SocialProvider;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.util.ReflectionTestUtils;

class OAuthSuccessHandlerTest {

    private static final String SECRET = "donggree-test-jwt-secret-key-must-be-at-least-256-bits-long";

    private final MemberAccessGuard accessGuard = mock(MemberAccessGuard.class);
    private final com.donggree.user.internal.application.SocialAccountService social =
            mock(com.donggree.user.internal.application.SocialAccountService.class);
    private final OAuthSuccessHandler handler = new OAuthSuccessHandler(
            new JwtTokenProvider(new JwtProperties(SECRET, 1_800_000L, 604_800_000L)), accessGuard, social);
    private Member member;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(handler, "frontendRedirectUrl", "http://localhost:5173/login/callback");
        member = Member.registerKakaoMember("kakao-1", "a@example.invalid");
        ReflectionTestUtils.setField(member, "id", 7L);
    }

    @Test
    void 기존_계정_확인_후_새_네이버_인증은_동그리_페이지에서_계속한다() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var flow = SocialFlow.manage(7L, SocialProvider.NAVER, SocialProvider.KAKAO, null);
        var proof = new SocialIdentity(SocialProvider.KAKAO, "kakao-1", null);
        given(social.verifiedOwner(proof, 7L)).willReturn(7L);
        flow.save(request.getSession());
        request.setAttribute(SocialFlow.KEY, flow.version().toString());

        handler.onAuthenticationSuccess(request, response, authentication("kakao", "kakao-1"));

        var pending = SocialFlow.current(request.getSession());
        assertThat(pending.awaitingNaverLink()).isTrue();
        assertThat(pending.proof()).isEqualTo(proof);
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173/login/callback?social=continue");
        assertThat(response.getHeader("Set-Cookie")).isNull();
    }

    @Test
    void 새_네이버_인증_성공은_연결_확인만_요청하고_회원_세션을_바꾸지_않는다() throws Exception {
        var request = new MockHttpServletRequest();
        var response = new MockHttpServletResponse();
        var flow = SocialFlow.manage(7L, SocialProvider.NAVER, SocialProvider.KAKAO, null)
                .authenticated(new SocialIdentity(SocialProvider.KAKAO, "kakao-1", null), 7L);
        flow.save(request.getSession());
        request.setAttribute(SocialFlow.KEY, flow.version().toString());

        handler.onAuthenticationSuccess(request, response, authentication("naver", "naver-1"));

        var pending = SocialFlow.current(request.getSession());
        assertThat(pending.ready()).isTrue();
        assertThat(pending.proof()).isEqualTo(flow.proof());
        assertThat(pending.candidate()).isEqualTo(new SocialIdentity(SocialProvider.NAVER, "naver-1", null));
        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173/login/callback?social=confirm");
        assertThat(response.getHeader("Set-Cookie")).isNull();
        org.mockito.Mockito.verifyNoInteractions(social);
    }

    @Test
    void 정지_회원은_토큰_없이_정지_내용만_로그인_콜백으로_넘긴다() throws Exception {
        given(accessGuard.findRestriction(7L))
                .willReturn(Optional.of(new AccessRestriction(LocalDateTime.of(2026, 12, 13, 10, 0), 30, true)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(new MockHttpServletRequest(), response, authentication());

        assertThat(response.getRedirectedUrl())
                .startsWith("http://localhost:5173/login/callback?")
                .contains("suspendedUntil=2026-12-13T10:00")
                .contains("suspensionDays=30")
                .contains("suspensionByReport=true")
                .doesNotContain("accessToken");
        assertThat(response.getHeader("Set-Cookie")).isNull();
        verify(social, never()).saveSession(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void 로그인_성공은_URL에_토큰_없이_Secure_HttpOnly_쿠키를_보낸다() throws Exception {
        given(accessGuard.findRestriction(7L)).willReturn(Optional.empty());
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();

        handler.onAuthenticationSuccess(request, response, authentication());

        assertThat(response.getRedirectedUrl()).isEqualTo("http://localhost:5173/login/callback?login=success");
        var token = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(social).saveSession(ArgumentMatchers.eq(7L), ArgumentMatchers.any(), token.capture());
        assertThat(token.getValue()).isNotBlank();
        assertThat(response.getHeader("Set-Cookie"))
                .startsWith("refreshToken=" + token.getValue() + ";")
                .contains("HttpOnly", "Secure", "SameSite=Lax");
    }

    private org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken authentication() {
        given(social.login(ArgumentMatchers.any())).willReturn(Optional.of(member));
        return authentication("kakao", "kakao-1");
    }

    private org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken authentication(
            String provider, String subject) {
        var user = new org.springframework.security.oauth2.core.user.DefaultOAuth2User(
                java.util.List.of(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_USER")),
                Map.of("id", subject),
                "id");
        return new org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken(
                user, user.getAuthorities(), provider);
    }
}
