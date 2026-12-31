package com.donggree.global.config;

import java.util.ArrayList;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientProperties;
import org.springframework.boot.autoconfigure.security.oauth2.client.OAuth2ClientPropertiesMapper;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.oauth2.client.endpoint.RestClientAuthorizationCodeTokenResponseClient;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.util.Assert;
import org.springframework.util.LinkedMultiValueMap;

/** 플래그가 꺼진 제공자는 인증 경로에도 등록하지 않는다. */
@Configuration
@EnableConfigurationProperties(OAuth2ClientProperties.class)
public class SocialClients {
    @Bean
    ClientRegistrationRepository socialRegistrations(OAuth2ClientProperties props, Environment env) {
        var clients = new ArrayList<>(
                new OAuth2ClientPropertiesMapper(props).asClientRegistrations().values());
        if (env.getProperty("app.features.social-login", Boolean.class, false)) {
            if (env.getProperty("app.features.google-login", Boolean.class, false)) {
                clients.add(configure(
                        CommonOAuth2Provider.GOOGLE.getBuilder("google").scope("openid", "email"), env, "GOOGLE"));
            }
            if (env.getProperty("app.features.naver-login", Boolean.class, false)) {
                clients.add(configure(
                        ClientRegistration.withRegistrationId("naver")
                                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                                .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_POST)
                                .authorizationUri("https://nid.naver.com/oauth2.0/authorize")
                                .tokenUri("https://nid.naver.com/oauth2.0/token")
                                .userInfoUri("https://openapi.naver.com/v1/nid/me")
                                .userNameAttributeName("response")
                                .clientName("네이버"),
                        env,
                        "NAVER"));
            }
        }
        return new InMemoryClientRegistrationRepository(clients);
    }

    static RestClientAuthorizationCodeTokenResponseClient tokenClient() {
        var client = new RestClientAuthorizationCodeTokenResponseClient();
        client.addParametersConverter(grant -> {
            var parameters = new LinkedMultiValueMap<String, String>();
            if ("naver".equals(grant.getClientRegistration().getRegistrationId())) {
                parameters.set(
                        "state",
                        grant.getAuthorizationExchange()
                                .getAuthorizationRequest()
                                .getState());
            }
            return parameters;
        });
        return client;
    }

    private static ClientRegistration configure(ClientRegistration.Builder builder, Environment env, String name) {
        String id = env.getRequiredProperty(name + "_CLIENT_ID");
        String secret = env.getRequiredProperty(name + "_CLIENT_SECRET");
        Assert.hasText(id, "로그인 클라이언트 ID 누락");
        Assert.hasText(secret, "로그인 클라이언트 시크릿 누락");
        return builder.clientId(id)
                .clientSecret(secret)
                .redirectUri("{baseUrl}/oauth/callback/{registrationId}")
                .build();
    }
}
