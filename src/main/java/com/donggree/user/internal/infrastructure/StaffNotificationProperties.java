package com.donggree.user.internal.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 교직원 승인 요청 운영 알림 설정. 웹훅 주소는 비밀값이라 환경변수로만 받고 로그·문서에 남기지 않는다.
 *
 * @param discordWebhookUrl 디스코드 채널 웹훅 주소. 비우면 알림을 보내지 않는다
 */
@ConfigurationProperties(prefix = "app.staff-notification")
public record StaffNotificationProperties(String discordWebhookUrl) {

    public boolean enabled() {
        return discordWebhookUrl != null && !discordWebhookUrl.isBlank();
    }
}
