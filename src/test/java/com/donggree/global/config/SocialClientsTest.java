package com.donggree.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.user.internal.domain.enums.SocialProvider;
import com.donggree.user.internal.infrastructure.SocialAuthorizationResolver;
import com.donggree.user.internal.infrastructure.SocialFlow;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientProperties;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.web.MockHttpServletRequest;

class SocialClientsTest {
    @Test
    void 계정_연결은_제공자별_재인증을_요청하고_콜백과_state를_보존한다() {
        var env = new MockEnvironment().withProperty("app.features.social-login", "true");
        for (String provider : java.util.List.of("google", "naver")) {
            env.setProperty("app.features." + provider + "-login", "true");
            env.setProperty(provider.toUpperCase(java.util.Locale.ROOT) + "_CLIENT_ID", "dummy");
            env.setProperty(provider.toUpperCase(java.util.Locale.ROOT) + "_CLIENT_SECRET", "dummy");
        }
        var registrations = new SocialClients().socialRegistrations(new OAuth2ClientProperties(), env);
        var resolver = new SocialAuthorizationResolver(registrations);
        for (String provider : java.util.List.of("google", "naver")) {
            var path = "/oauth2/authorization/" + provider;
            var request = new MockHttpServletRequest("GET", path);
            request.setServletPath(path);
            request.setParameter("social", "1");
            assertThat(resolver.resolve(request).getAdditionalParameters()).doesNotContainKeys("prompt", "auth_type");
            request.removeParameter("social");
            var proof = SocialProvider.valueOf(provider.toUpperCase(java.util.Locale.ROOT));
            SocialFlow.manage(7L, SocialProvider.KAKAO, proof, null).save(request.getSession());
            var auth = resolver.resolve(request);
            assertThat(auth.getRedirectUri()).isEqualTo("http://localhost/oauth/callback/" + provider);
            assertThat(auth.getAuthorizationRequestUri())
                    .contains("state="
                            + java.net.URLEncoder.encode(auth.getState(), java.nio.charset.StandardCharsets.UTF_8));
            if (provider.equals("google"))
                assertThat(auth.getAuthorizationRequestUri()).contains("prompt=select_account", "nonce=");
            else assertThat(auth.getAuthorizationRequestUri()).contains("auth_type=reauthenticate");
        }
    }
}
