package com.donggree.notification.internal.infrastructure;

import com.donggree.notification.internal.application.NotificationClock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

@Component
public class KoreaNotificationClock implements NotificationClock {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }
}
