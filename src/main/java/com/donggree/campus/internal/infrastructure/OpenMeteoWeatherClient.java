package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.WeatherClient;
import com.donggree.campus.internal.domain.Weather;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** Open-Meteo(인증키 없음, CC BY 4.0). 학교 위치의 지금 기온과 오늘 예보를 받는다. */
@Component
@RequiredArgsConstructor
public class OpenMeteoWeatherClient implements WeatherClient {

    private static final String URL = "https://api.open-meteo.com/v1/forecast?latitude=37.558&longitude=127.0"
            + "&current=temperature_2m"
            + "&daily=weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max"
            + "&timezone={timezone}&forecast_days=1";

    private final CampusHttp http;
    private final ObjectMapper objectMapper;

    @Override
    public Weather fetch() {
        try {
            JsonNode body = objectMapper.readTree(http.get(URL, "Asia/Seoul"));
            JsonNode daily = body.path("daily");
            return new Weather(
                    round(body.path("current").path("temperature_2m")),
                    round(daily.path("temperature_2m_max").path(0)),
                    round(daily.path("temperature_2m_min").path(0)),
                    round(daily.path("precipitation_probability_max").path(0)),
                    Weather.Sky.fromWmoCode(round(daily.path("weather_code").path(0))));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static int round(JsonNode value) {
        if (!value.isNumber()) throw new IllegalStateException("날씨 값이 없습니다.");
        return (int) Math.round(value.asDouble());
    }
}
