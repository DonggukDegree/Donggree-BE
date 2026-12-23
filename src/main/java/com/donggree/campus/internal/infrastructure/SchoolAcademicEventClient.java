package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.AcademicEventClient;
import com.donggree.campus.internal.domain.AcademicEvent;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;
import org.springframework.stereotype.Component;

/** 학교 누리집의 학사일정 표. */
@Component
@RequiredArgsConstructor
public class SchoolAcademicEventClient implements AcademicEventClient {

    private static final String URL = "https://www.dongguk.edu/schedule/detail?schedule_info_seq=22";
    private static final Pattern DATE = Pattern.compile("(\\d{4})\\.(\\d{2})\\.(\\d{2})");
    /** 학부생이 할 일이 아닌 일정 */
    private static final Pattern NOT_FOR_STUDENTS = Pattern.compile("대학원|WISE|기준일|성적처리\\(입력\\)");

    private static final Pattern GRADUATE_OFFICE_ONLY = Pattern.compile("주관부서:\\s*(대학원실|WISE캠퍼스)");

    private final CampusHttp http;

    @Override
    public List<AcademicEvent> fetch() {
        return parse(new String(http.get(URL), StandardCharsets.UTF_8));
    }

    static List<AcademicEvent> parse(String html) {
        List<AcademicEvent> events = new ArrayList<>();
        for (Element row : Jsoup.parse(html).select(".schedule table tr")) {
            List<Element> cells = row.select("> td");
            if (cells.size() < 2) continue;
            List<LocalDate> dates = dates(cells.get(0).text());
            String title = cells.get(1).ownText().strip();
            if (dates.isEmpty()
                    || title.isEmpty()
                    || NOT_FOR_STUDENTS.matcher(title).find()
                    || GRADUATE_OFFICE_ONLY.matcher(cells.get(1).text()).find()) continue;
            events.add(new AcademicEvent(title.replaceFirst("^\\d{4}학년도\\s*", ""), dates.getFirst(), dates.getLast()));
        }
        if (events.isEmpty()) throw new IllegalStateException("학사일정 표를 찾지 못했습니다.");
        events.sort(Comparator.comparing(AcademicEvent::startsOn));
        return List.copyOf(events);
    }

    private static List<LocalDate> dates(String text) {
        List<LocalDate> dates = new ArrayList<>();
        Matcher matcher = DATE.matcher(text);
        while (matcher.find()) {
            dates.add(LocalDate.of(
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)),
                    Integer.parseInt(matcher.group(3))));
        }
        return dates;
    }
}
