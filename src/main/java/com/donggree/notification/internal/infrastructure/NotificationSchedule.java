package com.donggree.notification.internal.infrastructure;

import com.donggree.notification.internal.application.NotificationClock;
import com.donggree.notification.internal.application.NotificationSender;
import com.donggree.notification.internal.application.NotificationService;
import com.donggree.notification.internal.domain.NotificationMessage;
import com.donggree.notification.internal.domain.NotificationTopic;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매일 아침 새 추리 문제를 알리고, 새벽에 보관 기간이 지난 알림을 지운다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.features", name = "notification", havingValue = "true")
@RequiredArgsConstructor
public class NotificationSchedule {

    private final NotificationSender sender;
    private final NotificationService notificationService;
    private final NotificationClock clock;

    @Scheduled(cron = "0 30 8 * * *", zone = "Asia/Seoul")
    public void notifyDailyMystery() {
        LocalDate today = clock.now().toLocalDate();
        sender.sendToSubscribers(
                new NotificationMessage(NotificationTopic.GAME, "정각원에 새 사건이 도착했어요", "/mystery", "mystery:" + today));
    }

    @Scheduled(cron = "0 50 3 * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        notificationService.deleteExpired();
    }
}
