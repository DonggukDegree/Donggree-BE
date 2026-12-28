package com.donggree.global.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/** 기존 SSO 세션이 자동으로 다른 계정을 선택하지 않도록 제공자별 확인 단계를 요청한다. */
@Component
public class SocialAuthorizationResolver implements OAuth2AuthorizationRequestResolver {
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
        if (auth == null || !"1".equals(req.getParameter("social"))) return auth;
        String id = auth.getAttribute("registration_id");
        return OAuth2AuthorizationRequest.from(auth)
                .additionalParameters(params -> {
                    switch (id) {
                        case "kakao" -> params.put("prompt", "login");
                        case "naver" -> params.put("auth_type", "reauthenticate");
                        case "google" -> params.put("prompt", "select_account");
                        default -> throw new IllegalArgumentException("지원하지 않는 로그인 수단");
                    }
                })
                .authorizationRequestUri(builder -> builder.build())
                .build();
    }
}
