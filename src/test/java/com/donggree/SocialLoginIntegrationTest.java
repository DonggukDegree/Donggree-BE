package com.donggree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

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
