package com.donggree.commute.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.donggree.commute.internal.domain.Escalator;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class SeoulMetroEscalatorClientTest {

    private static final String BASE = "http://openapi.seoul.go.kr:8088/test-key/json/SeoulMetroFaciInfo/";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();

    @Test
    void 모든_쪽을_받아_출구별로_한_대라도_멈췄는지_모은다() {
        respond("1/1000/", page(row("동대입구(3)", "6번 출입구", "사용가능", "ES"), row("충무로(4)", "1번 출입구", "사용가능", "ES")));
        respond("1001/2000/", page(row("동대입구(3)", "6번 출입구", "보수중", "ES"), row("충무로(4)", "1번 출입구", "보수중", "EV")));

        assertThat(client("test-key").fetchStopped())
                .contains(Map.of(Escalator.DONGGUK_6, true, Escalator.CHUNGMURO_1, false));
        server.verify();
    }

    @Test
    void 데이터에_없는_출구는_결과에_넣지_않는다() {
        respond("1/1000/", page(row("서울역(1)", "6번 출입구", "사용가능", "ES")));
        respond("1001/2000/", page());
        assertThat(client("test-key").fetchStopped()).contains(Map.of());
    }

    @Test
    void 키가_없으면_요청하지_않고_오류_응답이면_빈_값이다() {
        assertThat(client(" ").fetchStopped()).isEmpty();
        server.verify();

        respond("1/1000/", "{\"RESULT\":{\"CODE\":\"INFO-100\",\"MESSAGE\":\"인증키가 유효하지 않습니다.\"}}");
        assertThat(client("test-key").fetchStopped()).isEmpty();
    }

    @Test
    void 서버_오류여도_예외를_던지지_않는다() {
        server.expect(requestTo(BASE + "1/1000/")).andRespond(withServerError());
        assertThat(client("test-key").fetchStopped()).isEmpty();
    }

    private void respond(String path, String body) {
        server.expect(requestTo(BASE + path)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private SeoulMetroEscalatorClient client(String key) {
        return new SeoulMetroEscalatorClient(new SeoulOpenApiProperties(key), builder.build());
    }

    private static String page(String... rows) {
        return "{\"SeoulMetroFaciInfo\":{\"list_total_count\":1500,\"row\":[" + String.join(",", rows) + "]}}";
    }

    private static String row(String station, String position, String status, String type) {
        return "{\"STN_NM\":\"%s\",\"INSTL_PSTN\":\"%s\",\"USE_YN\":\"%s\",\"ELVTR_SE\":\"%s\"}"
                .formatted(station, position, status, type);
    }
}
