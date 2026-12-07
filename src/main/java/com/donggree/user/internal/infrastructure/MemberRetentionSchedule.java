package com.donggree.user.internal.infrastructure;

import com.donggree.user.internal.application.MemberRetentionService;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 매일 새벽 탈퇴 후 1년이 지난 회원의 카카오 회원번호를 파기한다. 실패해도 다음 날 다시 처리한다. */
@Configuration
@EnableScheduling
@RequiredArgsConstructor
public class MemberRetentionSchedule {

    private final MemberRetentionService retentionService;

    // 탈퇴 시각(deletedAt)과 같은 서버 기본 시간대로 비교한다.
    @Scheduled(cron = "0 40 3 * * *", zone = "Asia/Seoul")
    public void purgeExpiredOauthIds() {
        retentionService.purgeExpiredOauthIds(LocalDateTime.now());
    }
}
