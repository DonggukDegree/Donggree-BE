package com.donggree.club.internal.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 동아리 요청 운영 알림 설정. 웹훅 주소는 비밀값이라 환경변수로만 받고 로그·문서에 남기지 않는다.
 * 신고·교직원 알림과 채널을 나누기 위해 웹훅을 따로 둔다.
 *
 * @param discordWebhookUrl 디스코드 채널 웹훅 주소. 비우면 알림을 보내지 않는다
 */
@ConfigurationProperties(prefix = "app.club-notification")
public record ClubNotificationProperties(String discordWebhookUrl) {

    public boolean enabled() {
        return discordWebhookUrl != null && !discordWebhookUrl.isBlank();
    }
}
