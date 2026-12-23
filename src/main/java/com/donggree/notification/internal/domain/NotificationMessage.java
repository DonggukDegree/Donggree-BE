package com.donggree.notification.internal.domain;

import java.util.regex.Pattern;

/**
 * 보낼 알림 내용. 링크는 동그리 안의 경로만 받아 알림으로 다른 사이트에 보내지 못하게 한다.
 *
 * @param dedupKey 같은 회원에게 같은 알림을 두 번 만들지 않기 위한 키
 */
public record NotificationMessage(NotificationTopic topic, String title, String link, String dedupKey) {

    public static final int TITLE_MAX_LENGTH = 100;
    public static final int LINK_MAX_LENGTH = 200;
    public static final int KEY_MAX_LENGTH = 100;

    private static final Pattern INTERNAL_PATH = Pattern.compile("/(?![/\\\\])[^\\s\\\\]*");

    public NotificationMessage {
        if (topic == null || !topic.isSendable()) throw new IllegalArgumentException("보낼 수 있는 알림 종류가 아닙니다");
        if (title == null || title.isBlank() || title.length() > TITLE_MAX_LENGTH) {
            throw new IllegalArgumentException("알림 문구는 1~100자입니다");
        }
        if (link == null
                || link.length() > LINK_MAX_LENGTH
                || !INTERNAL_PATH.matcher(link).matches()) {
            throw new IllegalArgumentException("알림 링크는 동그리 안의 경로만 씁니다");
        }
        if (dedupKey == null || dedupKey.isBlank() || dedupKey.length() > KEY_MAX_LENGTH) {
            throw new IllegalArgumentException("알림 중복 확인 키가 필요합니다");
        }
    }
}
