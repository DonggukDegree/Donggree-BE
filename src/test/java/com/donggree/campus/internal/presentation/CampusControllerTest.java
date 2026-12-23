package com.donggree.campus.internal.presentation;

import static org.mockito.BDDMockito.given;
import static org.springframework.restdocs.mockmvc.MockMvcRestDocumentation.document;
import static org.springframework.restdocs.mockmvc.RestDocumentationRequestBuilders.get;
import static org.springframework.restdocs.payload.PayloadDocumentation.fieldWithPath;
import static org.springframework.restdocs.payload.PayloadDocumentation.responseFields;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.campus.internal.application.CampusBoard;
import com.donggree.campus.internal.application.readmodel.CampusReadModel;
import com.donggree.campus.internal.application.readmodel.CampusReadModel.CafeteriaMenu;
import com.donggree.campus.internal.domain.AcademicEvent;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.FineDust;
import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.domain.ReadingRoom;
import com.donggree.campus.internal.domain.ReadingRoom.Library;
import com.donggree.campus.internal.domain.Weather;
import com.donggree.campus.internal.domain.Weather.Rain;
import com.donggree.campus.internal.domain.Weather.Sky;
import com.donggree.global.support.RestDocsSupport;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

class CampusControllerTest extends RestDocsSupport {

    private final CampusBoard board = Mockito.mock(CampusBoard.class);

    @Override
    protected Object initController() {
        return new CampusController(board);
    }

    @Test
    void 오늘의_캠퍼스를_조회한다() throws Exception {
        given(board.read())
                .willReturn(new CampusReadModel(
                        new Weather(8, 8, 1, Sky.CLEAR, new Rain(15, false), 4),
                        FineDust.of(42, 32),
                        List.of(new ReadingRoom(Library.CENTRAL, "IF Zone", 2, 78, 79)),
                        List.of(new CafeteriaMenu(
                                Cafeteria.SANGNOK_3,
                                List.of(new Meal("중식", "집밥", "7,000원", List.of("삼겹살김치찜", "통살새우까스"))))),
                        List.of(new AcademicEvent(
                                "1학기 학부 수강 신청", LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 5)))));

        mockMvc.perform(get("/api/campus/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.cafeterias[0].name").value("상록원 3층"))
                .andDo(document(
                        "campus-today",
                        responseFields(
                                fieldWithPath("isSuccess").description("성공 여부"),
                                fieldWithPath("code").description("응답 코드"),
                                fieldWithPath("message").description("응답 메시지"),
                                fieldWithPath("result.weather.temperature").description("지금 기온(섭씨)"),
                                fieldWithPath("result.weather.highest").description("오늘 최고 기온"),
                                fieldWithPath("result.weather.lowest").description("오늘 최저 기온"),
                                fieldWithPath("result.weather.sky")
                                        .description("지금 날씨. CLEAR, CLOUDY, FOG, RAIN, SNOW, THUNDER"),
                                fieldWithPath("result.weather.maxGust").description("지금부터 자정 사이의 최대 순간풍속(m/s)"),
                                fieldWithPath("result.weather.rain")
                                        .description("지금부터 자정 사이에 처음 오는 비나 눈. 예보가 없으면 null"),
                                fieldWithPath("result.weather.rain.startHour").description("시작하는 시(0~23)"),
                                fieldWithPath("result.weather.rain.snow").description("눈이면 true"),
                                fieldWithPath("result.fineDust.pm10").description("미세먼지(㎍/㎥). 점검 중이면 null"),
                                fieldWithPath("result.fineDust.pm25").description("초미세먼지(㎍/㎥). 점검 중이면 null"),
                                fieldWithPath("result.fineDust.grade")
                                        .description("GOOD(좋음), NORMAL(보통), BAD(나쁨), VERY_BAD(매우나쁨)"),
                                fieldWithPath("result.readingRooms[].library")
                                        .description("CENTRAL(중앙도서관), LAW(법학도서관)"),
                                fieldWithPath("result.readingRooms[].name").description("열람실 이름"),
                                fieldWithPath("result.readingRooms[].floor").description("층"),
                                fieldWithPath("result.readingRooms[].available").description("빈자리 수"),
                                fieldWithPath("result.readingRooms[].total").description("전체 좌석 수"),
                                fieldWithPath("result.cafeterias[].id")
                                        .description("SANGNOK_3, SANGNOK_1, DFLEX, NAMSAN"),
                                fieldWithPath("result.cafeterias[].name").description("식당 이름"),
                                fieldWithPath("result.cafeterias[].sourceUrl").description("학교가 식단을 올리는 화면"),
                                fieldWithPath("result.cafeterias[].meals[].time")
                                        .description("끼니. 예: 중식"),
                                fieldWithPath("result.cafeterias[].meals[].corner")
                                        .description("코너 이름. 없으면 빈 문자열"),
                                fieldWithPath("result.cafeterias[].meals[].price")
                                        .description("가격 문구. 메뉴마다 다르면 빈 문자열"),
                                fieldWithPath("result.cafeterias[].meals[].menus")
                                        .description("메뉴"),
                                fieldWithPath("result.events[].title").description("학사일정"),
                                fieldWithPath("result.events[].startsOn").description("시작일"),
                                fieldWithPath("result.events[].endsOn").description("종료일"))));
    }
}
