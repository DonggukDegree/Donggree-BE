package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.FineDustClient;
import com.donggree.campus.internal.domain.FineDust;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

/** 서울 열린데이터광장의 "서울시 권역별 실시간 대기환경 현황". 측정소가 매시간 잰 값을 준다. */
@Component
public class SeoulFineDustClient implements FineDustClient {

    private static final String URL = "http://openapi.seoul.go.kr:8088/{key}/json/RealtimeCityAir/1/25/";
    private static final String DISTRICT = "중구";

    private final CampusHttp http;
    private final ObjectMapper objectMapper;
    private final String key;

    public SeoulFineDustClient(
            CampusHttp http, ObjectMapper objectMapper, @Value("${app.seoul-open-api.key:}") String key) {
        this.http = http;
        this.objectMapper = objectMapper;
        this.key = key.strip();
    }

    @Override
    public Optional<FineDust> fetch() {
        if (key.isEmpty()) return Optional.empty();
        for (JsonNode row : request().path("RealtimeCityAir").path("row")) {
            if (DISTRICT.equals(row.path("MSRSTN_NM").asText())) {
                return Optional.of(FineDust.of(concentration(row.path("PM")), concentration(row.path("FPM"))));
            }
        }
        throw new IllegalStateException("중구 측정값이 없습니다.");
    }

    /** 주소에 인증키가 들어가고 예외 문구에 주소가 남을 수 있어, 원래 예외를 이어 붙이지 않는다. */
    private JsonNode request() {
        try {
            return objectMapper.readTree(http.get(URL, key));
        } catch (RestClientException | IOException exception) {
            throw new IllegalStateException(
                    "대기환경 요청 실패: " + exception.getClass().getSimpleName());
        }
    }

    /** 점검 중인 측정소는 0이나 빈 값을 준다. */
    private static Integer concentration(JsonNode value) {
        double number = value.asDouble(0);
        return number > 0 ? (int) Math.round(number) : null;
    }
}
