package com.donggree.campus.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

import com.donggree.campus.internal.application.readmodel.CampusReadModel.CafeteriaMenu;
import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.ReadingRoom.Library;
import com.donggree.campus.internal.domain.Weather;
import com.donggree.campus.internal.domain.Weather.Sky;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CampusBoardTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 12, 0);
    private static final Weather WEATHER = new Weather(8, 8, 1, Sky.CLEAR, null, 4);
    private static final List<Meal> MEALS = List.of(new Meal("중식", "집밥", "7,000원", List.of("김치찜")));

    private final WeatherClient weatherClient = mock(WeatherClient.class);
    private final FineDustClient dustClient = mock(FineDustClient.class);
    private final ReadingRoomClient roomClient = mock(ReadingRoomClient.class);
    private final AcademicEventClient eventClient = mock(AcademicEventClient.class);
    private final MealClient coop = mock(MealClient.class);
    private final MealClient dflex = mock(MealClient.class);
    private final CampusClock clock = mock(CampusClock.class);
    private final CampusBoard board =
            new CampusBoard(weatherClient, dustClient, roomClient, eventClient, List.of(coop, dflex), clock);

    @BeforeEach
    void now() {
        given(clock.now()).willReturn(NOW);
    }

    @Test
    void 처음에는_비어_있고_한_곳이_실패해도_나머지를_보여준다() {
        assertThat(board.read().weather()).isNull();
        assertThat(board.read().readingRooms()).isEmpty();

        given(weatherClient.fetch()).willThrow(new IllegalStateException());
        given(roomClient.fetch()).willReturn(List.of(new ReadingRoom(Library.CENTRAL, "IF Zone", 2, 1, 2)));
        given(coop.fetch(any())).willThrow(new IllegalStateException());
        given(dflex.fetch(any())).willReturn(Map.of(Cafeteria.DFLEX, MEALS));
        board.refreshWeather();
        board.refreshReadingRooms();
        board.refreshMeals();

        assertThat(board.read().weather()).isNull();
        assertThat(board.read().readingRooms()).hasSize(1);
        assertThat(board.read().cafeterias())
                .contains(new CafeteriaMenu(Cafeteria.DFLEX, MEALS), new CafeteriaMenu(Cafeteria.SANGNOK_1, null));
    }

    @Test
    void 실패하면_마지막_값을_쓰다가_너무_오래되면_내보내지_않는다() {
        given(weatherClient.fetch()).willReturn(WEATHER).willThrow(new IllegalStateException());
        board.refreshWeather();
        given(clock.now()).willReturn(NOW.plusHours(3));
        board.refreshWeather();
        assertThat(board.read().weather()).isEqualTo(WEATHER);
        given(clock.now()).willReturn(NOW.plusHours(3).plusSeconds(1));
        assertThat(board.read().weather()).isNull();
    }

    @Test
    void 인증키가_없으면_미세먼지만_비운다() {
        given(dustClient.fetch()).willReturn(Optional.empty(), Optional.of(FineDust.of(42, 32)));
        assertThat(board.read().fineDust()).isNull();
        board.refreshFineDust();
        assertThat(board.read().fineDust()).isNull();
        board.refreshFineDust();
        assertThat(board.read().fineDust()).isEqualTo(FineDust.of(42, 32));
    }

    @Test
    void 날짜가_바뀌면_어제_메뉴와_지난_일정을_보여주지_않는다() {
        LocalDate today = NOW.toLocalDate();
        given(coop.fetch(today)).willReturn(Map.of(Cafeteria.SANGNOK_3, MEALS));
        given(dflex.fetch(today)).willReturn(Map.of());
        given(eventClient.fetch())
                .willReturn(List.of(
                        new AcademicEvent("지난 일정", today.minusDays(1), today.plusDays(3)),
                        new AcademicEvent("오늘 일정", today, today),
                        new AcademicEvent("다음 일정", today.plusDays(1), today.plusDays(2))));
        board.refreshMeals();
        board.refreshEvents();
        assertThat(board.read().cafeterias()).contains(new CafeteriaMenu(Cafeteria.SANGNOK_3, MEALS));
        assertThat(board.read().events()).extracting(AcademicEvent::title).containsExactly("오늘 일정", "다음 일정");

        given(clock.now()).willReturn(NOW.plusDays(1));
        assertThat(board.read().cafeterias()).contains(new CafeteriaMenu(Cafeteria.SANGNOK_3, null));
        assertThat(board.read().events()).extracting(AcademicEvent::title).containsExactly("다음 일정");
    }
}
