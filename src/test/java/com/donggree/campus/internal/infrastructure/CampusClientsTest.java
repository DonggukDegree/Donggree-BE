package com.donggree.campus.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.FineDust.Grade;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.ReadingRoom.Library;
import com.donggree.campus.internal.domain.Weather;
import com.donggree.campus.internal.domain.Weather.Rain;
import com.donggree.campus.internal.domain.Weather.Sky;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDate;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CampusClientsTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server =
            MockRestServiceServer.bindTo(builder).build();
    private final CampusHttp http = new CampusHttp(builder.build());

    @Test
    void 날씨를_정수로_읽고_지금_이후_첫_비를_찾는다() {
        respond("https://api.open-meteo.com/", weather("[90,10,59,60,95]", "[61,3,3,3,71]"));
        assertThat(weatherAt(1).fetch()).isEqualTo(new Weather(8, 8, -1, Sky.CLOUDY, new Rain(3, false), 16));
    }

    @Test
    void 눈을_구분하고_지난_비는_알리지_않는다() {
        respond("https://api.open-meteo.com/", weather("[90,10,10,10,95]", "[61,3,3,3,71]"));
        assertThat(weatherAt(1).fetch().rain()).isEqualTo(new Rain(4, true));
        server.reset();
        respond("https://api.open-meteo.com/", weather("[90,10,10]", "[61,3,3]"));
        assertThat(weatherAt(1).fetch().rain()).isNull();
    }

    @Test
    void 날씨_값이_없으면_실패한다() {
        respond("https://api.open-meteo.com/", "{}");
        assertThatThrownBy(() -> weatherAt(1).fetch()).isInstanceOf(IllegalStateException.class);
    }

    private OpenMeteoWeatherClient weatherAt(int hour) {
        return new OpenMeteoWeatherClient(
                http, new ObjectMapper(), () -> LocalDate.of(2026, 12, 23).atTime(hour, 30));
    }

    private static String weather(String probabilities, String codes) {
        return """
                {"current":{"temperature_2m":7.8,"weather_code":3},
                "hourly":{"precipitation_probability":%s,"weather_code":%s,
                "wind_gusts_10m":[20.1,3.2,15.6]},
                "daily":{"temperature_2m_max":[8.4],"temperature_2m_min":[-0.6]}}"""
                .formatted(probabilities, codes);
    }

    @ParameterizedTest
    @CsvSource({"0,CLEAR", "3,CLOUDY", "45,FOG", "61,RAIN", "80,RAIN", "71,SNOW", "86,SNOW", "95,THUNDER"})
    void 날씨_코드를_묶는다(int code, Sky expected) {
        assertThat(Sky.fromWmoCode(code)).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "30,15,GOOD",
        "31,15,NORMAL",
        "42,32,NORMAL",
        "42,36,BAD",
        "151,10,VERY_BAD",
        ",76,VERY_BAD",
        "80,,NORMAL"
    })
    void 미세먼지와_초미세먼지_중_나쁜_등급을_쓴다(Integer pm10, Integer pm25, Grade expected) {
        assertThat(FineDust.of(pm10, pm25).grade()).isEqualTo(expected);
    }

    @Test
    void 중구_미세먼지를_읽고_점검_중인_값은_비운다() {
        respond(
                "http://openapi.seoul.go.kr:8088/test-key/",
                """
                {"RealtimeCityAir":{"row":[{"MSRSTN_NM":"종로구","PM":90.0,"FPM":80.0},
                {"MSRSTN_NM":"중구","PM":42.0,"FPM":0.0}]}}""");
        assertThat(new SeoulFineDustClient(http, new ObjectMapper(), " test-key ").fetch())
                .contains(FineDust.of(42, null));
    }

    @Test
    void 미세먼지는_인증키가_없으면_요청하지_않고_실패해도_키를_남기지_않는다() {
        assertThat(new SeoulFineDustClient(http, new ObjectMapper(), "").fetch())
                .isEmpty();
        respond("http://openapi.seoul.go.kr:8088/test-key/", "<RESULT><CODE>INFO-100</CODE></RESULT>");
        assertThatThrownBy(() -> new SeoulFineDustClient(http, new ObjectMapper(), "test-key").fetch())
                .isInstanceOf(IllegalStateException.class)
                .hasNoCause()
                .hasMessageNotContaining("test-key");
    }

    @Test
    void 중앙도서관_열람실만_읽는다() {
        respond(
                "https://lib.dongguk.edu/",
                """
                {"data":{"list":[
                {"name":"IF Zone","floor":2,"roomType":{"id":12},"branch":{"id":1},"seats":{"total":79,"available":78}},
                {"name":"보덕열람실","floor":1,"roomType":{"id":16},"branch":{"id":1},"seats":{"total":153,"available":127}},
                {"name":"세스코열람실","branch":{"id":3},"seats":{"total":258,"available":252}}]}}""");
        assertThat(new LibraryReadingRoomClient(http, new ObjectMapper()).fetch())
                .containsExactly(
                        new ReadingRoom(Library.CENTRAL, "IF Zone", 2, 78, 79),
                        new ReadingRoom(Library.LAW, "보덕열람실", 1, 127, 153));
    }

    @Test
    void 학사일정에서_학부생과_관계없는_일정을_빼고_이른_순으로_준다() {
        String html = "<div class='schedule'><table>"
                + row("2027.02.01. ~ 2027.02.05.", "2027학년도 1학기 학부 수강 신청<a>바로가기</a><p>(주관부서: 학사지원팀)</p>")
                + row("2026.12.14.", "종강<p></p>")
                + row("2027.01.04. ~ 2027.01.07.", "2027학년도 1학기 복학 신청(1차)<p>(주관부서: 학사지원팀/대학원실)</p>")
                + row("2027.01.18. ~ 2027.01.29.", "일반대학원 종합시험 접수<p>(주관부서: 대학원실)</p>")
                + row("2026.12.21. ~ 2026.12.28.", "2027학년도 1학기 학·석사연계과정 신청<p>(주관부서: 대학원실)</p>")
                + "</table></div>";
        assertThat(SchoolAcademicEventClient.parse(html))
                .containsExactly(
                        new AcademicEvent("종강", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14)),
                        new AcademicEvent("1학기 복학 신청(1차)", LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 7)),
                        new AcademicEvent("1학기 학부 수강 신청", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 5)));
        assertThatThrownBy(() -> SchoolAcademicEventClient.parse("<p>점검 중</p>"))
                .isInstanceOf(IllegalStateException.class);
    }

    private void respond(String url, String body) {
        server.expect(requestTo(Matchers.startsWith(url))).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private static String row(String date, String title) {
        return "<tr><th>월</th><td>" + date + "</td><td>" + title + "</td></tr>";
    }
}
