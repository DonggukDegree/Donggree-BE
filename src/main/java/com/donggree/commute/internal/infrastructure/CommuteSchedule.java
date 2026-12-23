package com.donggree.commute.internal.infrastructure;

import com.donggree.commute.internal.application.EscalatorService;
import com.donggree.commute.internal.application.OfficialEscalatorBoard;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 15분마다 공식 상태를 받고, 한 시간마다 지난 제보를 지운다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.features", name = "commute", havingValue = "true")
@RequiredArgsConstructor
public class CommuteSchedule {

    private final OfficialEscalatorBoard officialBoard;
    private final EscalatorService escalatorService;

    @Scheduled(fixedDelay = 15, timeUnit = TimeUnit.MINUTES)
    public void refreshOfficial() {
        officialBoard.refresh();
    }

    @Scheduled(cron = "0 5 * * * *", zone = "Asia/Seoul")
    public void deleteExpired() {
        escalatorService.deleteExpired();
    }
}
