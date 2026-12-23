package com.donggree.commute.internal.infrastructure;

import com.donggree.commute.internal.application.OfficialEscalatorClient;
import com.donggree.commute.internal.domain.Escalator;
import com.fasterxml.jackson.databind.JsonNode;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * 서울 열린데이터광장의 "서울교통공사 교통약자 이용시설 승강기 가동현황"을 받는다.
 * 역으로 거르는 조건이 없어 전체(약 2,800건)를 1,000건씩 받는다. 인증키가 주소에 들어가므로 주소와 예외 문구는 로그에 남기지 않는다.
 */
@Slf4j
@Component
public class SeoulMetroEscalatorClient implements OfficialEscalatorClient {

    private static final String URL = "http://openapi.seoul.go.kr:8088/{key}/json/SeoulMetroFaciInfo/{from}/{to}/";
    private static final Duration TIMEOUT = Duration.ofSeconds(10);
    private static final int PAGE_SIZE = 1000;
    private static final int MAX_PAGES = 10;
    private static final String ESCALATOR_TYPE = "ES";
    private static final String RUNNING = "사용가능";

    private final SeoulOpenApiProperties properties;
    private final RestClient restClient;

    @Autowired
    public SeoulMetroEscalatorClient(SeoulOpenApiProperties properties, RestClient.Builder restClientBuilder) {
        this(properties, restClientBuilder.requestFactory(requestFactory()).build());
    }

    /** 테스트에서 가짜 서버에 묶은 클라이언트를 넣는다. */
    SeoulMetroEscalatorClient(SeoulOpenApiProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    @Override
    public Optional<Map<Escalator, Boolean>> fetchStopped() {
        if (!properties.enabled()) return Optional.empty();
        try {
            Map<Escalator, Boolean> stopped = new EnumMap<>(Escalator.class);
            int total = PAGE_SIZE;
            for (int page = 0; page < MAX_PAGES && page * PAGE_SIZE < total; page++) {
                JsonNode body = restClient
                        .get()
                        .uri(URL, properties.key().strip(), page * PAGE_SIZE + 1, (page + 1) * PAGE_SIZE)
                        .retrieve()
                        .body(JsonNode.class);
                JsonNode result = body == null ? null : body.get("SeoulMetroFaciInfo");
                if (result == null) {
                    log.warn("[commute] 승강기 가동현황 응답에 데이터가 없습니다. code={}", errorCode(body));
                    return Optional.empty();
                }
                total = result.path("list_total_count").asInt();
                result.path("row").forEach(row -> collect(row, stopped));
            }
            if (stopped.size() < Escalator.values().length) {
                log.warn("[commute] 승강기 가동현황에서 일부 출구를 찾지 못했습니다. found={}", stopped.keySet());
            }
            return Optional.of(stopped);
        } catch (RuntimeException exception) {
            log.warn("[commute] 승강기 가동현황 조회 실패. type={}", exception.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private static void collect(JsonNode row, Map<Escalator, Boolean> stopped) {
        String status = row.path("USE_YN").asText("").strip();
        if (!ESCALATOR_TYPE.equals(row.path("ELVTR_SE").asText()) || status.isEmpty()) return;
        for (Escalator escalator : Escalator.values()) {
            if (escalator.matches(
                    row.path("STN_NM").asText(""), row.path("INSTL_PSTN").asText(""))) {
                stopped.merge(escalator, !RUNNING.equals(status), Boolean::logicalOr);
            }
        }
    }

    private static String errorCode(JsonNode body) {
        return body == null ? "" : body.path("RESULT").path("CODE").asText("");
    }

    private static JdkClientHttpRequestFactory requestFactory() {
        var factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(TIMEOUT).build());
        factory.setReadTimeout(TIMEOUT);
        return factory;
    }
}
