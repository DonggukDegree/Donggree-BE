package com.donggree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.SocialProvider;
import com.donggree.user.internal.infrastructure.SocialFlow;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

@SpringBootTest(
        properties = {
            "app.features.social-login=true",
            "app.features.social-writes=true",
            "app.features.google-login=true",
            "app.features.naver-login=true",
            "GOOGLE_CLIENT_ID=test-google",
            "GOOGLE_CLIENT_SECRET=test-only",
            "NAVER_CLIENT_ID=test-naver",
            "NAVER_CLIENT_SECRET=test-only"
        })
@AutoConfigureMockMvc
class SocialLoginIntegrationTest {
    @Autowired
    MockMvc mvc;

    @ParameterizedTest
    @ValueSource(strings = {"KAKAO", "GOOGLE"})
    void 기존_계정_확인_후_새_네이버는_일반_인증으로_연결하고_취소해도_로그인되지_않는다(String provider) throws Exception {
        var session = new MockHttpSession();
        var proof = SocialProvider.valueOf(provider);
        var flow = SocialFlow.manage(7L, SocialProvider.NAVER, proof, null)
                .authenticated(new SocialIdentity(proof, "verified", null), 7L);
        flow.save(session);

        var result = mvc.perform(
                        get("/oauth2/authorization/naver").param("social", "1").session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        var query = UriComponentsBuilder.fromUriString(result.getResponse().getRedirectedUrl())
                .build(true)
                .getQueryParams();
        assertThat(query).doesNotContainKey("auth_type");
        assertThat(URLDecoder.decode(query.getFirst("redirect_uri"), StandardCharsets.UTF_8))
                .isEqualTo("http://localhost/oauth/callback/naver");
        var callback = mvc.perform(get("/oauth/callback/naver")
                        .session(session)
                        .param("state", URLDecoder.decode(query.getFirst("state"), StandardCharsets.UTF_8))
                        .param("error", "access_denied"))
                .andExpect(status().is3xxRedirection())
                .andExpect(cookie().doesNotExist("refreshToken"))
                .andReturn();
        assertThat(callback.getRequest().getAttribute(SocialFlow.KEY))
                .isEqualTo(flow.version().toString());
        assertThat(callback.getResponse().getRedirectedUrl()).endsWith("?error=social_failed&method=naver");
    }

    @Test
    void 다른_수단_해제_전_기존_네이버로_본인을_확인할_때는_재인증한다() throws Exception {
        var session = new MockHttpSession();
        SocialFlow.manage(7L, SocialProvider.KAKAO, SocialProvider.NAVER, 3L).save(session);
        var result = mvc.perform(
                        get("/oauth2/authorization/naver").param("social", "1").session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        assertThat(result.getResponse().getRedirectedUrl()).contains("auth_type=reauthenticate");
    }

    @ParameterizedTest
    @ValueSource(strings = {"kakao", "google", "naver"})
    void 인증_시작과_제공자_취소는_회원_세션을_발급하지_않는다(String provider) throws Exception {
        var session = new MockHttpSession();
        var result = mvc.perform(get("/oauth2/authorization/" + provider).session(session))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        var query = UriComponentsBuilder.fromUriString(result.getResponse().getRedirectedUrl())
                .build(true)
                .getQueryParams();
        String redirect = URLDecoder.decode(query.getFirst("redirect_uri"), StandardCharsets.UTF_8);
        assertThat(redirect).isEqualTo("http://localhost/oauth/callback/" + provider);
        var callback = mvc.perform(get("/oauth/callback/" + provider)
                        .session(session)
                        .param("state", URLDecoder.decode(query.getFirst("state"), StandardCharsets.UTF_8))
                        .param("error", "access_denied"))
                .andExpect(status().is3xxRedirection())
                .andExpect(cookie().doesNotExist("refreshToken"))
                .andReturn()
                .getResponse()
                .getRedirectedUrl();
        assertThat(callback).startsWith("http://localhost:5173/login/callback?error=login_failed");
        if (!provider.equals("kakao")) assertThat(callback).endsWith("&method=" + provider);
    }

    @Test
    void 계정_목록은_로그인을_요구하고_가입_확인은_신뢰하는_출처만_허용한다() throws Exception {
        mvc.perform(get("/api/users/me/social-accounts")).andExpect(status().isUnauthorized());
        mvc.perform(post("/auth/social/confirm")).andExpect(status().isForbidden());
        mvc.perform(post("/auth/social/signup").header("Origin", "https://example.invalid"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/auth/social/status")).andExpect(status().isConflict());
    }
}
