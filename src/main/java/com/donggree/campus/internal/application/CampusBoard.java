package com.donggree.campus.internal.application;

import com.donggree.campus.internal.application.readmodel.CampusReadModel;
import com.donggree.campus.internal.application.readmodel.CampusReadModel.CafeteriaMenu;
import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.Weather;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 마지막으로 받은 캠퍼스 정보를 메모리에 둔다. 회원 요청은 이 값만 읽어 바깥 서비스가 느리거나 멈춰도 홈이 느려지지 않는다.
 * 한 곳이 실패해도 나머지는 그대로 보여주고, 실패가 이어지면 오래된 값은 내보내지 않는다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CampusBoard {

    private static final Duration WEATHER_MAX_AGE = Duration.ofHours(3);
    private static final Duration SEAT_MAX_AGE = Duration.ofMinutes(20);
    private static final Duration EVENT_MAX_AGE = Duration.ofDays(7);
    private static final int EVENT_LIMIT = 10;

    private final WeatherClient weatherClient;
    private final FineDustClient fineDustClient;
    private final ReadingRoomClient readingRoomClient;
    private final AcademicEventClient eventClient;
    private final List<MealClient> mealClients;
    private final CampusClock clock;

    private volatile Fetched<Weather> weather;
    private volatile Fetched<Optional<FineDust>> fineDust;
    private volatile Fetched<List<ReadingRoom>> readingRooms;
    private volatile Fetched<List<AcademicEvent>> events;
    private final Map<Cafeteria, DailyMeals> meals = new ConcurrentHashMap<>();

    public void refreshWeather() {
        weather = fetch("날씨", weatherClient::fetch, weather);
    }

    public void refreshFineDust() {
        fineDust = fetch("미세먼지", fineDustClient::fetch, fineDust);
    }

    public void refreshReadingRooms() {
        readingRooms = fetch("열람실", readingRoomClient::fetch, readingRooms);
    }

    public void refreshEvents() {
        events = fetch("학사일정", eventClient::fetch, events);
    }

    public void refreshMeals() {
        LocalDate today = clock.now().toLocalDate();
        for (MealClient client : mealClients) {
            Fetched<Map<Cafeteria, List<Meal>>> fetched = fetch("학식", () -> client.fetch(today), null);
            if (fetched == null) continue;
            fetched.value().forEach((cafeteria, items) -> meals.put(cafeteria, new DailyMeals(today, items)));
        }
    }

    public CampusReadModel read() {
        LocalDate today = clock.now().toLocalDate();
        List<AcademicEvent> upcoming = fresh(events, EVENT_MAX_AGE, List.<AcademicEvent>of()).stream()
                .filter(event -> !event.startsOn().isBefore(today))
                .limit(EVENT_LIMIT)
                .toList();
        List<CafeteriaMenu> menus = Arrays.stream(Cafeteria.values())
                .map(cafeteria -> {
                    DailyMeals daily = meals.get(cafeteria);
                    return new CafeteriaMenu(
                            cafeteria, daily == null || !daily.date().equals(today) ? null : daily.meals());
                })
                .toList();
        return new CampusReadModel(
                fresh(weather, WEATHER_MAX_AGE, null),
                fresh(fineDust, WEATHER_MAX_AGE, Optional.<FineDust>empty()).orElse(null),
                fresh(readingRooms, SEAT_MAX_AGE, List.of()),
                menus,
                upcoming);
    }

    private <T> T fresh(Fetched<T> fetched, Duration maxAge, T fallback) {
        return fetched == null || fetched.at().isBefore(clock.now().minus(maxAge)) ? fallback : fetched.value();
    }

    private <T> Fetched<T> fetch(String name, Supplier<T> source, Fetched<T> previous) {
        try {
            return new Fetched<>(source.get(), clock.now());
        } catch (RuntimeException exception) {
            log.warn(
                    "[campus] {} 조회 실패. type={}, message={}",
                    name,
                    exception.getClass().getSimpleName(),
                    exception.getMessage());
            return previous;
        }
    }

    private record Fetched<T>(T value, LocalDateTime at) {}

    private record DailyMeals(LocalDate date, List<Meal> meals) {}
}
