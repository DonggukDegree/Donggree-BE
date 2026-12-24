package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.MealClient;
import com.donggree.campus.internal.domain.Cafeteria;
import com.donggree.campus.internal.domain.Meal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/** 학교 누리집의 D-Flex 주간 식단표. 이번 주 게시글에 붙은 PDF에서 오늘 메뉴를 읽는다. */
@Component
@RequiredArgsConstructor
public class DflexMealClient implements MealClient {

    private static final String BASE = "https://www.dongguk.edu";
    private static final Pattern POST_ID = Pattern.compile("goDetail\\((\\d+)\\)");
    private static final Pattern WEEK =
            Pattern.compile("(\\d{4})[.-](\\d{1,2})[.-](\\d{1,2})\\.?\\s*~\\s*(\\d{4})[.-](\\d{1,2})[.-](\\d{1,2})");
    private static final Pattern FILE = Pattern.compile("downGO\\('([^']*\\.pdf)','([^']*)','([^']*)'\\)");

    private final CampusHttp http;

    /** 같은 주에는 게시글과 PDF를 다시 받지 않는다. */
    private volatile Weekly weekly;

    @Override
    public Map<Cafeteria, List<Meal>> fetch(LocalDate date) {
        String postId = findPost(new String(http.get(BASE + "/article/FOODDFLEX/list"), StandardCharsets.UTF_8), date);
        if (postId == null) return Map.of();
        Weekly current = weekly;
        if (current == null || !current.postId().equals(postId)) {
            current = new Weekly(postId, DflexMenuPdf.parse(download(postId)));
            weekly = current;
        }
        List<Meal> meals = current.meals().get(date.getMonthValue() * 100 + date.getDayOfMonth());
        return meals == null ? Map.of() : Map.of(Cafeteria.DFLEX, meals);
    }

    /** 오늘이 들어 있는 주의 게시글 번호. 아직 올라오지 않았으면 null */
    static String findPost(String html, LocalDate date) {
        for (Element link : Jsoup.parse(html).select(".board_list a[onclick]")) {
            Matcher id = POST_ID.matcher(link.attr("onclick"));
            Matcher week = WEEK.matcher(link.select(".tit").text());
            if (id.find() && week.find() && !date.isBefore(dateOf(week, 1)) && !date.isAfter(dateOf(week, 4)))
                return id.group(1);
        }
        return null;
    }

    private byte[] download(String postId) {
        Matcher file = FILE.matcher(
                new String(http.get(BASE + "/article/FOODDFLEX/detail/{id}", postId), StandardCharsets.UTF_8));
        if (!file.find()) throw new IllegalStateException("D-Flex 식단표 파일을 찾지 못했습니다.");
        return http.get(
                BASE + "/cmmn/fileDown.do?filename={name}&filepath={path}&filerealname={real}",
                file.group(1),
                file.group(2),
                file.group(3));
    }

    private static LocalDate dateOf(Matcher matcher, int group) {
        return LocalDate.of(
                Integer.parseInt(matcher.group(group)),
                Integer.parseInt(matcher.group(group + 1)),
                Integer.parseInt(matcher.group(group + 2)));
    }

    private record Weekly(String postId, Map<Integer, List<Meal>> meals) {}
}
