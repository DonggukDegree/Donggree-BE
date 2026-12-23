package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.MealClient;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.Meal;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/** 생활협동조합의 "오늘의 식단" 화면. 상록원 1층과 3층을 읽는다. */
@Component
@RequiredArgsConstructor
public class CoopMealClient implements MealClient {

    private static final String URL = "https://dgucoop.dongguk.edu/store/store.php?w=4&l=1";
    private static final Charset CHARSET = Charset.forName("MS949");
    private static final Map<String, Cafeteria> TITLES =
            Map.of("상록원3층식당", Cafeteria.SANGNOK_3, "상록원1층식당", Cafeteria.SANGNOK_1);
    private static final Pattern CORNER = Pattern.compile("^\\*{2,}\\s*([^*]+?)\\s*\\*{2,}$");
    /** 원산지, 운영 시간, 안내 문구처럼 메뉴가 아닌 줄 */
    private static final Pattern NOT_MENU = Pattern.compile("^[(*※]|:\\s*[가-힣,]*산|^\\d{1,2}:\\d{2}\\s*~|휴무");

    private final CampusHttp http;

    @Override
    public Map<Cafeteria, List<Meal>> fetch(LocalDate date) {
        return parse(new String(http.get(URL), CHARSET), date);
    }

    static Map<Cafeteria, List<Meal>> parse(String html, LocalDate date) {
        Document document = Jsoup.parse(html);
        // 자정 무렵 어제 식단을 오늘 것으로 저장하지 않게 화면의 날짜를 확인한다.
        String heading = document.text().replace(" ", "");
        if (!heading.contains(date.getMonthValue() + "월" + date.getDayOfMonth() + "일")
                && !heading.contains("%02d월%02d일".formatted(date.getMonthValue(), date.getDayOfMonth()))) {
            throw new IllegalStateException("오늘 식단이 아닙니다.");
        }
        Map<Cafeteria, List<Meal>> meals = new EnumMap<>(Cafeteria.class);
        for (Element title : document.select("td.menu_st")) {
            Cafeteria cafeteria = TITLES.get(title.text().replaceAll("\\(.*|\\s", ""));
            Element table = title.closest("table").nextElementSibling();
            if (cafeteria != null && table != null && table.is("table")) meals.put(cafeteria, readTable(table));
        }
        if (meals.isEmpty()) throw new IllegalStateException("식단 표를 찾지 못했습니다.");
        return meals;
    }

    private static List<Meal> readTable(Element table) {
        List<Element> rows = table.select("> tbody > tr");
        List<String> corners =
                rows.isEmpty() ? List.of() : rows.getFirst().select("> td").eachText();
        List<Meal> meals = new ArrayList<>();
        String time = "";
        for (Element row : rows.stream().skip(1).toList()) {
            int column = 0;
            for (Element cell : row.select("> td")) {
                if (!cell.hasClass("ft2")) {
                    time = cell.text().strip();
                    continue;
                }
                column++;
                String corner = corners.size() > column && corners.size() > 2 ? corners.get(column) : "";
                Meal meal = readCell(cell, time, corner.replaceAll("\\(.*", "").strip());
                if (meal != null) meals.add(meal);
            }
        }
        return List.copyOf(meals);
    }

    /** 쉬거나 비어 있는 칸이면 null */
    private static Meal readCell(Element cell, String time, String header) {
        String corner = header;
        String price = "";
        List<String> menus = new ArrayList<>();
        for (Element part : cell.select("td")) {
            if (part != cell && part.select("td").size() > 1) continue;
            if (part == cell && !cell.select("table").isEmpty()) continue;
            part.select("br").before("\\n");
            for (String raw : part.wholeText().replace("\\n", "\n").split("\n")) {
                String line = raw.strip();
                Matcher matcher = CORNER.matcher(line);
                if (matcher.matches()) corner = matcher.group(1);
                else if (line.startsWith("￦") || line.startsWith("₩"))
                    price = line.substring(1).strip() + "원";
                else if (!line.isEmpty() && !NOT_MENU.matcher(line).find()) menus.add(line);
            }
        }
        return menus.isEmpty() ? null : new Meal(time, corner, price, List.copyOf(menus));
    }
}
