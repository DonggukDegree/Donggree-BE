package com.donggree.campus.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.campus.internal.domain.Meal;
import com.donggree.campus.internal.infrastructure.DflexMenuPdf.Text;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class DflexMealTest {

    @Test
    void 글자_위치로_날짜와_끼니와_코너를_나눈다() {
        // 2026년 12월 4주차 식단표에서 잰 위치(수요일과 금요일)
        var meals = DflexMenuPdf.read(List.of(
                new Text("12월 23일", 640, 705, 160),
                new Text("12월 24일", 806, 872, 160),
                new Text("12월 25일", 975, 1041, 160),
                new Text("수요일", 651, 693, 181),
                new Text("목요일", 818, 860, 181),
                new Text("금요일", 987, 1029, 181),
                new Text("(뚝)매콤치즈불닭", 618, 726, 201),
                new Text("(뚝)돼지고기간장불고기", 764, 914, 201),
                new Text("&라면사리", 638, 706, 222),
                new Text("쌀밥", 658, 686, 242),
                new Text("6,500원", 207, 250, 263),
                new Text("중식", 112, 140, 306),
                new Text("숙주나물/배추김치", 613, 731, 306),
                new Text("함박오므라이스", 623, 721, 348),
                new Text("7,500원", 206, 249, 410),
                new Text("배추김치", 644, 701, 452),
                new Text("뚝)돼지고기간장불고기", 766, 912, 494),
                new Text("석식", 131, 159, 547),
                new Text("6,500원", 207, 250, 566),
                new Text("멕시칸샐러드", 630, 714, 578),
                new Text("특정식품의 알레르기가 있는 고객님께서는", 244, 939, 652)));

        assertThat(meals.get(1223))
                .containsExactly(
                        new Meal("중식", "A코너", "6,500원", List.of("매콤치즈불닭&라면사리", "쌀밥", "숙주나물/배추김치")),
                        new Meal("중식", "B코너", "7,500원", List.of("함박오므라이스", "배추김치")),
                        new Meal("석식", "", "6,500원", List.of("멕시칸샐러드")));
        assertThat(meals.get(1224))
                .containsExactly(
                        new Meal("중식", "A코너", "6,500원", List.of("돼지고기간장불고기")),
                        new Meal("석식", "", "6,500원", List.of("돼지고기간장불고기")));
        assertThat(meals.get(1225)).isEmpty();
    }

    @Test
    void 형식이_바뀌면_잘못된_메뉴_대신_실패한다() {
        assertThatThrownBy(() -> DflexMenuPdf.read(List.of(new Text("식단표", 0, 10, 10))))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void 두_가지_날짜_표기에서_오늘이_들어_있는_게시글을_고른다() {
        String html = "<div class='board_list'><ul>"
                + post(90, "주간식단표[2026-12-21 ~ 2026-12-25]")
                + post(88, "주간식단표[2026.12.07. ~ 2026.12.11.]") + "</ul></div>";
        assertThat(DflexMealClient.findPost(html, LocalDate.of(2026, 12, 25))).isEqualTo("90");
        assertThat(DflexMealClient.findPost(html, LocalDate.of(2026, 12, 7))).isEqualTo("88");
        assertThat(DflexMealClient.findPost(html, LocalDate.of(2026, 12, 26))).isNull();
    }

    private static String post(int id, String title) {
        return "<li><a href='#none' onclick='goDetail(" + id + ");'><p class='tit'>" + title + "</p></a></li>";
    }
}
