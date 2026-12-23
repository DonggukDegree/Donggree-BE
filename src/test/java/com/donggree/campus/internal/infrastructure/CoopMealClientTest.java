package com.donggree.campus.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.Meal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class CoopMealClientTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 23);

    @Test
    void 상록원_3층은_코너와_가격을_읽고_쉬는_칸과_원산지는_뺀다() {
        String html = page(title("상록원3층식당")
                + "<table><tr><td>구분</td><td>집밥</td><td>한그릇(한정판매)</td></tr>"
                + "<tr><td class='mft'>중식</td>"
                + cell("삼겹살김치찜(뚝)<br />\n(돼지:독일산)<br />\n통살새우까스<br />\n(배추,고춧가루:국내산)", "￦7,000")
                + cell("방중 휴무", "") + "</tr><tr><td class='mft'>석식</td>"
                + cell("교내행사로 휴무<br />\n*솥밥식당 18시까지 연장 운영*", "") + cell("", "") + "</tr></table>");

        assertThat(CoopMealClient.parse(html, TODAY).get(Cafeteria.SANGNOK_3))
                .containsExactly(new Meal("중식", "집밥", "7,000원", List.of("삼겹살김치찜(뚝)", "통살새우까스")));
    }

    @Test
    void 상록원_1층은_칸_안의_코너_이름과_메뉴별_가격을_읽는다() {
        String html = page(title("상록원1층식당(솥앤누들)")
                + "<table><tr><td>구분</td><td colspan='4'>메뉴</td></tr>"
                + "<tr><td rowspan='2'><span class='mft'>중·석식</span></td>"
                + cell("****솥밥****<br />\n11:00~17:30<br />\n(15:00~16:00 휴게시간)<br />\n콘치즈솥밥 5,000원 <br />\n<br />", "")
                + cell("****누들****<br />\n11:00~14:00<br />\n우동&돈까스set 6,800원", "") + "</tr>"
                + "<tr>" + cell("", "") + "</tr></table>");

        assertThat(CoopMealClient.parse(html, TODAY).get(Cafeteria.SANGNOK_1))
                .containsExactly(
                        new Meal("중·석식", "솥밥", "", List.of("콘치즈솥밥 5,000원")),
                        new Meal("중·석식", "누들", "", List.of("우동&돈까스set 6,800원")));
    }

    @Test
    void 쉬는_날은_빈_목록이고_날짜가_다르거나_표가_없으면_실패한다() {
        String closed = page(title("상록원3층식당") + "<table><tr><td>구분</td></tr><tr><td colspan='3'>휴무</td></tr></table>");
        assertThat(CoopMealClient.parse(closed, TODAY).get(Cafeteria.SANGNOK_3)).isEmpty();
        assertThatThrownBy(() -> CoopMealClient.parse(closed, TODAY.plusDays(1)))
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> CoopMealClient.parse(page(""), TODAY)).isInstanceOf(IllegalStateException.class);
    }

    private static String page(String body) {
        return "<html><body><p>12월 23일 의 식당별메뉴입니다.</p>" + body + "</body></html>";
    }

    private static String title(String name) {
        return "<table><tr><td class='menu_st'>" + name + "</td></tr></table>";
    }

    private static String cell(String menu, String price) {
        return "<td class='ft2'><table><tr><td>" + menu + "</td></tr><tr><td><span>" + price
                + "</span></td></tr></table></td>";
    }
}
