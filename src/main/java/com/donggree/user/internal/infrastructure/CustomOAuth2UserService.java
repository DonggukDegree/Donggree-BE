package com.donggree.user.internal.infrastructure;

import java.util.Map;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.stereotype.Service;

/** 네이버의 중첩 프로필은 인증된 사용자 식별자만 남긴다. Google은 Spring OIDC 경로로 처리한다. */
@Service
public class CustomOAuth2UserService extends DefaultOAuth2UserService {
    @Override
    public OAuth2User loadUser(OAuth2UserRequest request) {
        var user = super.loadUser(request);
        if ("naver".equals(request.getClientRegistration().getRegistrationId())) {
            Object response = user.getAttribute("response");
            if (!(response instanceof Map<?, ?> profile) || !(profile.get("id") instanceof String id) || id.isBlank())
                throw new OAuth2AuthenticationException("missing_user_id");
            return new DefaultOAuth2User(user.getAuthorities(), Map.of("id", id), "id");
        }
        return user;
    }
}
