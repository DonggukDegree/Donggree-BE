package com.donggree.notification.internal.application;

import com.donggree.club.event.ClubRecruitmentNoticeEvent;
import com.donggree.club.event.ClubRequestApprovedEvent;
import com.donggree.notification.internal.domain.NotificationMessage;
import com.donggree.notification.internal.domain.NotificationTopic;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 동아리 소식을 회원 알림으로 바꾼다. */
@Component
@ConditionalOnProperty(prefix = "app.features", name = "notification", havingValue = "true")
@RequiredArgsConstructor
public class ClubNotificationListener {

    private final NotificationSender sender;
    private final NotificationClock clock;

    @ApplicationModuleListener
    void on(ClubRecruitmentNoticeEvent event) {
        String title =
                event.closing() ? "찜한 " + event.clubName() + " 모집이 내일 끝나요" : "찜한 " + event.clubName() + " 모집이 오늘 시작돼요";
        String key = "club-" + (event.closing() ? "closing:" : "opening:") + event.recruitmentId();
        sender.send(
                event.memberId(),
                new NotificationMessage(NotificationTopic.CLUB, title, "/clubs/" + event.clubId(), key));
    }

    /** 승인 이벤트에는 요청 번호가 없어, 같은 동아리의 승인이 같은 분에 겹치면 한 번만 알린다. */
    @ApplicationModuleListener
    void on(ClubRequestApprovedEvent event) {
        if (event.memberId() == null) return;
        String key = "club-approved:" + event.clubId() + ":"
                + clock.now().truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
        sender.send(
                event.memberId(),
                new NotificationMessage(NotificationTopic.CLUB, "동아리 요청이 승인됐어요", "/clubs/" + event.clubId(), key));
    }
}
