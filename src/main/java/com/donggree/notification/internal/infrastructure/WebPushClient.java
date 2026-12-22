package com.donggree.notification.internal.infrastructure;

import com.donggree.notification.internal.application.PushClient;
import com.donggree.notification.internal.domain.Notification;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.domain.PushEndpoint;
import com.donggree.notification.internal.domain.PushSubscription;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.security.GeneralSecurityException;
import java.security.PrivateKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 브라우저 회사의 푸시 서버(Google, Apple, Mozilla, Microsoft)로 알림을 보낸다.
 * 키가 비었거나 잘못되면 보내지 않고, 앱은 그대로 뜬다. 기기 주소와 키, 알림 문구는 로그에 남기지 않는다.
 */
@Slf4j
@Component
public class WebPushClient implements PushClient {

    private static final Duration TIMEOUT = Duration.ofSeconds(5);
    /** 기기가 꺼져 있으면 하루까지 기다렸다 전달한다. */
    private static final long TIME_TO_LIVE_SECONDS = Duration.ofDays(1).toSeconds();

    private static final Duration TOKEN_LIFETIME = Duration.ofHours(12);
    private static final String OPT_OUT_GUIDE = "수신 거부: 마이 > 알림 설정";

    private final WebPushProperties properties;
    private final PrivateKey privateKey;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    @Autowired
    public WebPushClient(
            WebPushProperties properties, ObjectMapper objectMapper, RestClient.Builder restClientBuilder) {
        this(
                properties,
                objectMapper,
                restClientBuilder.requestFactory(requestFactory()).build());
    }

    /** 테스트에서 가짜 서버에 묶은 클라이언트를 넣는다. */
    WebPushClient(WebPushProperties properties, ObjectMapper objectMapper, RestClient restClient) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.restClient = restClient;
        this.privateKey = readPrivateKey(properties);
    }

    // 허용한 푸시 서버가 다른 주소로 넘기더라도 따라가지 않는다.
    private static JdkClientHttpRequestFactory requestFactory() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(TIMEOUT)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build());
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }

    private static PrivateKey readPrivateKey(WebPushProperties properties) {
        if (!properties.enabled()) return null;
        try {
            WebPushCrypto.publicKey(WebPushCrypto.decode(properties.publicKey()));
            return WebPushCrypto.privateKey(WebPushCrypto.decode(properties.privateKey()));
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            log.error("웹 푸시 키 형식이 잘못되어 기기 알림을 끕니다 event=\"web_push_key_invalid\"");
            return null;
        }
    }

    @Override
    public String publicKey() {
        return privateKey == null ? null : properties.publicKey();
    }

    @Override
    public Result push(PushSubscription subscription, Notification notification) {
        if (privateKey == null || !PushEndpoint.isAllowed(subscription.getEndpoint())) return Result.FAILED;
        try {
            URI endpoint = URI.create(subscription.getEndpoint());
            byte[] body =
                    WebPushCrypto.encrypt(payload(notification), subscription.getP256dh(), subscription.getAuth());
            String authorization = WebPushCrypto.authorization(
                    endpoint,
                    properties.subject(),
                    properties.publicKey(),
                    privateKey,
                    Instant.now().plus(TOKEN_LIFETIME));
            HttpStatusCode status = restClient
                    .post()
                    .uri(endpoint)
                    .header("Authorization", authorization)
                    .header("Content-Encoding", "aes128gcm")
                    .header("Content-Type", "application/octet-stream")
                    .header("TTL", String.valueOf(TIME_TO_LIVE_SECONDS))
                    .body(body)
                    .exchange((request, response) -> response.getStatusCode());
            if (status.is2xxSuccessful()) return Result.SENT;
            if (status.value() == 404 || status.value() == 410) return Result.GONE;
            logFailure(endpoint, "status_" + status.value());
        } catch (GeneralSecurityException | JsonProcessingException | RuntimeException exception) {
            logFailure(null, exception.getClass().getSimpleName());
        }
        return Result.FAILED;
    }

    private byte[] payload(Notification notification) throws JsonProcessingException {
        return objectMapper.writeValueAsBytes(Map.of(
                "id",
                notification.getId(),
                "topic",
                notification.getTopic().name(),
                "title",
                notification.getTitle(),
                "body",
                notification.getTopic() == NotificationTopic.MARKETING ? OPT_OUT_GUIDE : "",
                "link",
                notification.getLink()));
    }

    private static void logFailure(URI endpoint, String reason) {
        log.warn(
                "기기 알림 전송 실패 event=\"web_push_failure\" push_host=\"{}\" reason=\"{}\"",
                endpoint == null ? "" : endpoint.getHost(),
                reason);
    }
}
