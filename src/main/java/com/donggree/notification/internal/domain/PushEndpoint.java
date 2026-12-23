package com.donggree.notification.internal.domain;

import java.net.URI;
import java.util.List;

/**
 * 브라우저가 준 웹 푸시 주소. 서버가 이 주소로 직접 요청하므로, 아무 주소나 받으면 내부망 요청에 악용될 수 있다.
 * 브라우저 회사의 푸시 서버(https, 기본 포트)만 허용한다.
 */
public final class PushEndpoint {

    private static final List<String> HOSTS = List.of("fcm.googleapis.com", "updates.push.services.mozilla.com");
    private static final List<String> HOST_SUFFIXES = List.of(".push.apple.com", ".notify.windows.com");

    private PushEndpoint() {}

    public static boolean isAllowed(String endpoint) {
        if (endpoint == null || endpoint.length() > PushSubscription.ENDPOINT_MAX_LENGTH) return false;
        try {
            URI uri = URI.create(endpoint);
            String host = uri.getHost();
            return "https".equals(uri.getScheme())
                    && host != null
                    && uri.getPort() == -1
                    && uri.getUserInfo() == null
                    && uri.getFragment() == null
                    && (HOSTS.contains(host) || HOST_SUFFIXES.stream().anyMatch(host::endsWith));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
