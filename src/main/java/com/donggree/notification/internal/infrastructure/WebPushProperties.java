package com.donggree.notification.internal.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 웹 푸시(VAPID) 설정. 개인 키는 비밀값이라 환경변수로만 받고 로그와 문서에 남기지 않는다.
 *
 * @param publicKey  서버 공개 키(base64url, 65바이트). 비우면 기기로 보내지 않는다
 * @param privateKey 서버 개인 키(base64url, 32바이트)
 * @param subject    푸시 서버가 문제를 알릴 주소(https 또는 mailto)
 */
@ConfigurationProperties(prefix = "app.web-push")
public record WebPushProperties(String publicKey, String privateKey, String subject) {

    public boolean enabled() {
        return publicKey != null && !publicKey.isBlank() && privateKey != null && !privateKey.isBlank();
    }
}
