package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.CampusClock;
import com.donggree.campus.internal.application.WeatherClient;
import com.donggree.campus.internal.domain.Weather;
import com.donggree.campus.internal.domain.Weather.Rain;
import com.donggree.campus.internal.domain.Weather.Sky;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Open-Meteo(인증키 없음, CC BY 4.0). 학교 위치의 지금 날씨와 오늘 시간별 예보를 받는다. */
@Component
@RequiredArgsConstructor
public class OpenMeteoWeatherClient implements WeatherClient {

    private static final String URL = "https://api.open-meteo.com/v1/forecast?latitude=37.558&longitude=127.0"
            + "&current=temperature_2m,weather_code&hourly=weather_code,precipitation_probability,wind_gusts_10m&wind_speed_unit=ms"
            + "&daily=temperature_2m_max,temperature_2m_min"
            + "&timezone={timezone}&forecast_days=1";

    private static final int RAIN_PROBABILITY = 60;

    private final CampusHttp http;
    private final ObjectMapper objectMapper;
    private final CampusClock clock;

    @Override
    public Weather fetch() {
        try {
            JsonNode body = objectMapper.readTree(http.get(URL, "Asia/Seoul"));
            JsonNode daily = body.path("daily");
            int currentHour = clock.now().getHour();
            return new Weather(
                    round(body.path("current").path("temperature_2m")),
                    round(daily.path("temperature_2m_max").path(0)),
                    round(daily.path("temperature_2m_min").path(0)),
                    Sky.fromWmoCode(round(body.path("current").path("weather_code"))),
                    findRain(body.path("hourly"), currentHour),
                    findMaxGust(body.path("hourly"), currentHour));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    /** 지금 시부터 강수 확률이 높은 첫 시간. 시간별 값은 0시부터 차례로 온다. */
    private static Rain findRain(JsonNode hourly, int currentHour) {
        JsonNode probabilities = hourly.path("precipitation_probability");
        for (int hour = currentHour; hour < probabilities.size(); hour++) {
            if (probabilities.path(hour).asInt() < RAIN_PROBABILITY) continue;
            Sky sky = Sky.fromWmoCode(hourly.path("weather_code").path(hour).asInt());
            return new Rain(hour, sky == Sky.SNOW);
        }
        return null;
    }

    private static int findMaxGust(JsonNode hourly, int currentHour) {
        JsonNode gusts = hourly.path("wind_gusts_10m");
        double max = 0;
        for (int hour = currentHour; hour < gusts.size(); hour++) {
            max = Math.max(max, gusts.path(hour).asDouble());
        }
        return (int) Math.round(max);
    }

    private static int round(JsonNode value) {
        if (!value.isNumber()) throw new IllegalStateException("날씨 값이 없습니다.");
        return (int) Math.round(value.asDouble());
    }
}
