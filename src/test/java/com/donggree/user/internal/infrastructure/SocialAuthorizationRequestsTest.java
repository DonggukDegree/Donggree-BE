package com.donggree.user.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.user.internal.domain.enums.SocialProvider;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

class SocialAuthorizationRequestsTest {
    @Test
    void 재인증_옵션을_적용하지_않은_요청은_세션이_있어도_연결에_쓸_수_없다() {
        var requests = new SocialAuthorizationRequests();
        var req = new MockHttpServletRequest("GET", "/oauth/callback/kakao");
        var res = new MockHttpServletResponse();
        SocialFlow.manage(1L, SocialProvider.GOOGLE, SocialProvider.KAKAO, null).save(req.getSession());
        var auth = OAuth2AuthorizationRequest.authorizationCode()
                .clientId("test")
                .authorizationUri("https://example.invalid")
                .state("unbound")
                .attributes(a -> a.put("registration_id", "kakao"))
                .build();
        req.setParameter("social", "1");
        requests.saveAuthorizationRequest(auth, req, res);
        req.setParameter("state", "unbound");
        assertThat(requests.removeAuthorizationRequest(req, res)).isNotNull();
        assertThat(req.getAttribute(SocialFlow.KEY)).isEqualTo("expired");
    }

    @Test
    void 일치하는_state와_제공자에서만_재인증_목적을_한번_꺼낸다() {
        var requests = new SocialAuthorizationRequests();
        var req = new MockHttpServletRequest("GET", "/oauth/callback/kakao");
        var res = new MockHttpServletResponse();
        var flow = SocialFlow.manage(1L, SocialProvider.GOOGLE, SocialProvider.KAKAO, null);
        flow.save(req.getSession());
        var auth = OAuth2AuthorizationRequest.authorizationCode()
                .clientId("test")
                .authorizationUri("https://example.invalid")
                .state("first")
                .attributes(a -> {
                    a.put("registration_id", "kakao");
                    a.put(
                            SocialAuthorizationResolver.REAUTH_VERSION,
                            flow.version().toString());
                })
                .build();
        req.setParameter("social", "1");
        requests.saveAuthorizationRequest(auth, req, res);
        req.setParameter("state", "mismatch");
        assertThat(requests.removeAuthorizationRequest(req, res)).isNull();
        req.setParameter("state", "first");
        assertThat(requests.removeAuthorizationRequest(req, res)).isNotNull();
        assertThat(req.getAttribute(SocialFlow.KEY)).isEqualTo(flow.version().toString());
        assertThat(requests.removeAuthorizationRequest(req, res)).isNull();
        requests.saveAuthorizationRequest(auth, req, res);
        req.setRequestURI("/oauth/callback/google");
        assertThat(requests.removeAuthorizationRequest(req, res)).isNull();
    }
}
