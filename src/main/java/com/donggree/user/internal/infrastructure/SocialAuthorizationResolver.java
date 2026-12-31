package com.donggree.user.internal.infrastructure;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/** 서버가 확인한 연결 단계에 따라 제공자별 인증 옵션을 지정한다. */
@Component
public class SocialAuthorizationResolver implements OAuth2AuthorizationRequestResolver {
    static final String REAUTH_VERSION = SocialAuthorizationResolver.class.getName() + ".version";
    private final DefaultOAuth2AuthorizationRequestResolver delegate;

    public SocialAuthorizationResolver(ClientRegistrationRepository registrations) {
        delegate = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
    }

    public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
        return customize(request, delegate.resolve(request));
    }

    public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registration) {
        return customize(request, delegate.resolve(request, registration));
    }

    private OAuth2AuthorizationRequest customize(HttpServletRequest req, OAuth2AuthorizationRequest auth) {
        if (auth == null) return null;
        var session = req.getSession(false);
        // 재인증 조건과 제공자는 서버가 승인한 세션 단계에서만 결정한다.
        if (session == null
                || !(session.getAttribute(SocialFlow.KEY) instanceof SocialFlow flow)
                || !flow.expires().isAfter(Instant.now())
                || flow.signupPending()
                || flow.ready()) return auth;
        String id = flow.next().key();
        if (!id.equals(auth.getAttribute("registration_id"))) return auth;
        return OAuth2AuthorizationRequest.from(auth)
                .attributes(a -> a.put(REAUTH_VERSION, flow.version().toString()))
                .additionalParameters(params -> {
                    switch (id) {
                        case "kakao" -> params.put("prompt", "login");
                        case "naver" -> {
                            // 기존 수단으로 본인을 확인한 뒤 새 네이버 계정을 추가할 때만 일반 인증을 사용한다.
                            boolean addingNaver = flow.management() && flow.proof() != null && flow.removeId() == null;
                            if (!addingNaver) params.put("auth_type", "reauthenticate");
                        }
                        case "google" -> params.put("prompt", "select_account");
                        default -> throw new IllegalArgumentException("지원하지 않는 로그인 수단");
                    }
                })
                .authorizationRequestUri(builder -> builder.build())
                .build();
    }
}
