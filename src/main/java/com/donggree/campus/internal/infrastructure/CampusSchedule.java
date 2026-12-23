package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.CampusBoard;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

/** 바깥 서비스에 부담을 주지 않을 만큼만 다시 받는다. 서버를 켜면 바로 한 번씩 받는다. */
@Configuration
@EnableScheduling
@ConditionalOnProperty(prefix = "app.features", name = "campus", havingValue = "true")
@RequiredArgsConstructor
public class CampusSchedule {

    private final CampusBoard board;

    @Scheduled(fixedDelay = 5, timeUnit = TimeUnit.MINUTES)
    public void refreshReadingRooms() {
        board.refreshReadingRooms();
    }

    @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    public void refreshWeather() {
        board.refreshWeather();
    }

    @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    public void refreshFineDust() {
        board.refreshFineDust();
    }

    @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.MINUTES)
    public void refreshMeals() {
        board.refreshMeals();
    }

    /** 날짜가 바뀌면 새 식단을 바로 받는다. */
    @Scheduled(cron = "0 3 0 * * *", zone = "Asia/Seoul")
    public void refreshMealsAtMidnight() {
        board.refreshMeals();
    }

    @Scheduled(fixedDelay = 12, timeUnit = TimeUnit.HOURS)
    public void refreshEvents() {
        board.refreshEvents();
    }
}
