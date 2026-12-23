package com.donggree.notification.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.notification.internal.application.command.AdminNotificationCommand;
import com.donggree.notification.internal.application.exception.NotificationErrorCode;
import com.donggree.notification.internal.domain.NotificationMessage;
import com.donggree.notification.internal.domain.NotificationTopic;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 관리자가 직접 보내는 알림(학사일정, 공지, 마케팅 등). 같은 날 같은 내용은 한 번만 만들어 두 번 눌러도 다시 가지 않는다. */
@Service
@RequiredArgsConstructor
public class AdminNotificationService {

    /** 광고성 정보는 문구 맨 앞에 광고 표시가 있어야 한다. */
    static final String AD_PREFIX = "(광고) ";

    private final NotificationSender sender;
    private final NotificationClock clock;

    /** @return 새로 만든 알림 수 */
    public int send(AdminNotificationCommand command) {
        return sender.sendToSubscribers(toMessage(command));
    }

    private NotificationMessage toMessage(AdminNotificationCommand command) {
        String title = command.topic() == NotificationTopic.MARKETING
                        && !command.title().startsWith(AD_PREFIX.strip())
                ? AD_PREFIX + command.title()
                : command.title();
        String content = command.topic() + "|" + title + "|" + command.link();
        String key = "admin:" + clock.now().toLocalDate() + ":"
                + UUID.nameUUIDFromBytes(content.getBytes(StandardCharsets.UTF_8));
        try {
            return new NotificationMessage(command.topic(), title, command.link(), key);
        } catch (IllegalArgumentException exception) {
            throw new GeneralException(NotificationErrorCode.INVALID_MESSAGE);
        }
    }
}
