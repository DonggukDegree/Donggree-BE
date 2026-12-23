package com.donggree.club.internal.infrastructure;

import com.donggree.club.internal.application.ClubRecruitmentNoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매일 오전 10시 찜한 동아리의 모집 소식을 알린다. 알림 기능을 켠 곳에서만 돈다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.features", name = "notification", havingValue = "true")
@RequiredArgsConstructor
public class ClubRecruitmentNoticeSchedule {

    private final ClubRecruitmentNoticeService noticeService;

    @Scheduled(cron = "0 0 10 * * *", zone = "Asia/Seoul")
    public void publishTodayNotices() {
        noticeService.publishTodayNotices();
    }
}
