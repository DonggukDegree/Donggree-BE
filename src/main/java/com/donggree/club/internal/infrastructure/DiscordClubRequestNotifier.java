package com.donggree.club.internal.infrastructure;

import com.donggree.club.internal.application.ClubRequestNotifier;
import com.donggree.club.internal.application.event.ClubRequestSubmittedEvent;
import com.donggree.club.internal.domain.enums.ClubRequestType;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 관리자 승인이 필요한 동아리 요청을 디스코드 웹훅으로 알린다. 요청 종류·동아리 이름·요청 ID만 보내고
 * 요청자 회원 ID·동아리와의 관계·연락처는 보내지 않는다(관리자 동아리 관리 화면에서 확인).
 *
 * <p>본문에 멘션이 섞여도 울리지 않도록 allowed_mentions를 비우고, 동아리 이름의 줄바꿈·마크다운 기호는 지운다.
 * 알림 실패는 요청 접수와 무관하므로 경고 로그만 남기고 다시 던지지 않는다(웹훅 주소는 로그에 남기지 않음).
 */
@Slf4j
@Component
public class DiscordClubRequestNotifier implements ClubRequestNotifier {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);
    private static final int NAME_MAX_LENGTH = 40;

    private final ClubNotificationProperties properties;
    private final RestClient restClient;

    @Autowired
    public DiscordClubRequestNotifier(ClubNotificationProperties properties, RestClient.Builder restClientBuilder) {
        this(
                properties,
                restClientBuilder.requestFactory(timeoutRequestFactory()).build());
    }

    /** 테스트에서 가짜 서버에 묶은 클라이언트를 넣는다. */
    DiscordClubRequestNotifier(ClubNotificationProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    private static SimpleClientHttpRequestFactory timeoutRequestFactory() {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(TIMEOUT);
        requestFactory.setReadTimeout(TIMEOUT);
        return requestFactory;
    }

    @Override
    public void notifyClubRequestSubmitted(ClubRequestSubmittedEvent event) {
        if (!properties.enabled()) {
            return;
        }
        try {
            restClient
                    .post()
                    .uri(properties.discordWebhookUrl())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("content", content(event), "allowed_mentions", Map.of("parse", List.of())))
                    .retrieve()
                    .toBodilessEntity();
        } catch (RuntimeException exception) {
            log.warn(
                    "동아리 요청 알림 전송 실패 event=\"club_request_notification_failure\" request_id=\"{}\""
                            + " exception_type=\"{}\"",
                    event.requestId(),
                    exception.getClass().getSimpleName());
        }
    }

    static String content(ClubRequestSubmittedEvent event) {
        return "📮 " + label(event.type()) + " 요청이 들어왔어요. 「" + safeName(event.clubName()) + "」 요청 #" + event.requestId()
                + "\n관리자 동아리 관리 화면의 요청 목록에서 확인해주세요.";
    }

    private static String label(ClubRequestType type) {
        return switch (type) {
            case REGISTER -> "동아리 신규 등록";
            case EDIT -> "동아리 정보 수정";
            case RECRUITMENT -> "동아리 모집 등록";
        };
    }

    // 이름은 회원이 입력한 값이라 줄바꿈·디스코드 마크다운 기호를 지우고 길이를 줄인다.
    static String safeName(String name) {
        if (name == null || name.isBlank()) {
            return "이름 없음";
        }
        String plain = name.replaceAll("[\\r\\n]+", " ")
                .replaceAll("[*_~`|>#\\[\\]()@]", "")
                .strip();
        if (plain.isEmpty()) {
            return "이름 없음";
        }
        return plain.length() <= NAME_MAX_LENGTH ? plain : plain.substring(0, NAME_MAX_LENGTH) + "…";
    }
}
