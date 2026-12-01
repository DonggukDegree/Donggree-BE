package com.donggree.user.internal.infrastructure;

import com.donggree.user.internal.application.StaffApprovalNotifier;
import com.donggree.user.internal.application.event.StaffApprovalRequestedEvent;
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
 * 교직원 승인 요청을 디스코드 웹훅으로 알린다. 회원 ID와 닉네임만 보내고 이름·학번·이메일은 보내지 않는다.
 *
 * <p>닉네임에 @everyone 같은 멘션이 있어도 울리지 않도록 allowed_mentions를 비운다.
 * 알림 실패는 가입·유형 변경과 무관하므로 경고 로그만 남기고 다시 던지지 않는다(웹훅 주소는 로그에 남기지 않음).
 */
@Slf4j
@Component
public class DiscordStaffApprovalNotifier implements StaffApprovalNotifier {

    private static final Duration TIMEOUT = Duration.ofSeconds(3);

    private final StaffNotificationProperties properties;
    private final RestClient restClient;

    @Autowired
    public DiscordStaffApprovalNotifier(StaffNotificationProperties properties, RestClient.Builder restClientBuilder) {
        this(
                properties,
                restClientBuilder.requestFactory(timeoutRequestFactory()).build());
    }

    /** 테스트에서 가짜 서버에 묶은 클라이언트를 넣는다. */
    DiscordStaffApprovalNotifier(StaffNotificationProperties properties, RestClient restClient) {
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
    public void notifyStaffApprovalRequested(StaffApprovalRequestedEvent event) {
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
                    "교직원 승인 요청 알림 전송 실패 event=\"staff_notification_failure\" member_id=\"{}\""
                            + " exception_type=\"{}\"",
                    event.memberId(),
                    exception.getClass().getSimpleName());
        }
    }

    static String content(StaffApprovalRequestedEvent event) {
        String nickname = event.nickname() == null ? "닉네임 없음" : event.nickname();
        return "🙋 교직원 승인 요청이 들어왔어요. 회원 #" + event.memberId() + " (" + nickname + ")"
                + "\n관리자 회원 관리 화면에서 승인 대기 교직원을 확인해주세요.";
    }
}
