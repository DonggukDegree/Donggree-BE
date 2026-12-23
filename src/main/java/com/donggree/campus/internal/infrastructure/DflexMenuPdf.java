package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.domain.Meal;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

/**
 * D-Flex 주간 식단표 PDF 해석. 표의 선은 읽을 수 없어 글자 위치로 칸을 나눈다.
 * 날짜 머리글이 세로줄을, 왼쪽의 가격이 가로줄(점심 A코너, 점심 B코너, 저녁)을 정한다.
 */
final class DflexMenuPdf {

    private static final Pattern DAY = Pattern.compile("^(\\d{1,2})월\\s*(\\d{1,2})일$");
    private static final Pattern PRICE = Pattern.compile("^\\d{1,2},\\d{3}원$");
    private static final Pattern HOT_POT_MARK = Pattern.compile("^\\(?뚝\\)\\s*");
    private static final Pattern CLOSED = Pattern.compile("휴무|미운영|공휴일");

    private DflexMenuPdf() {}

    /** @return 월 * 100 + 일별 메뉴. 쉬는 날은 빈 목록 */
    static Map<Integer, List<Meal>> parse(byte[] pdf) {
        List<Text> texts = new ArrayList<>();
        try (PDDocument document = Loader.loadPDF(pdf)) {
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    TextPosition first = positions.getFirst();
                    TextPosition last = positions.getLast();
                    texts.add(new Text(
                            text.strip(),
                            first.getXDirAdj(),
                            last.getXDirAdj() + last.getWidthDirAdj(),
                            first.getYDirAdj()));
                }
            };
            stripper.setSortByPosition(true);
            stripper.setEndPage(1);
            stripper.getText(document);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
        return read(texts);
    }

    /** 글자와 위치만으로 해석한다. 테스트에서 실제 식단표의 위치를 넣는다. */
    static Map<Integer, List<Meal>> read(List<Text> texts) {
        List<Text> days = texts.stream()
                .filter(text -> DAY.matcher(text.value()).matches())
                .toList();
        if (days.size() < 2) throw new IllegalStateException("D-Flex 식단표의 날짜를 찾지 못했습니다.");
        double halfColumn = (days.get(1).center() - days.get(0).center()) / 2;
        double left = days.getFirst().center() - halfColumn;
        List<Text> prices = texts.stream()
                .filter(text -> text.end() < left && PRICE.matcher(text.value()).matches())
                .sorted(Comparator.comparingDouble(Text::y))
                .toList();
        if (prices.isEmpty()) throw new IllegalStateException("D-Flex 식단표의 가격을 찾지 못했습니다.");

        Map<Integer, List<Meal>> meals = new HashMap<>();
        for (Text day : days) {
            Matcher matcher = DAY.matcher(day.value());
            if (!matcher.matches()) continue;
            List<Meal> daily = new ArrayList<>();
            for (int row = 0; row < prices.size(); row++) {
                double y = prices.get(row).y();
                double above = row == 0 ? y - day.y() : (y - prices.get(row - 1).y()) / 2;
                double below =
                        row == prices.size() - 1 ? above : (prices.get(row + 1).y() - y) / 2;
                // 첫 줄은 요일 머리글 아래부터 읽는다.
                double top = row == 0 ? headerBottom(texts, day) : y - above;
                List<String> menus = menus(texts, day, halfColumn, top, y + below);
                if (!menus.isEmpty())
                    daily.add(new Meal(
                            time(texts, left, y),
                            corner(texts, left, prices, row),
                            prices.get(row).value(),
                            menus));
            }
            meals.put(
                    Integer.parseInt(matcher.group(1)) * 100 + Integer.parseInt(matcher.group(2)), List.copyOf(daily));
        }
        return meals;
    }

    private static double headerBottom(List<Text> texts, Text day) {
        return texts.stream()
                .filter(text -> text.value().endsWith("요일") && Math.abs(text.center() - day.center()) < 10)
                .mapToDouble(Text::y)
                .max()
                .orElse(day.y());
    }

    private static List<String> menus(List<Text> texts, Text day, double halfColumn, double top, double bottom) {
        List<String> menus = new ArrayList<>();
        texts.stream()
                .filter(text -> text.y() > top + 1
                        && text.y() < bottom
                        && Math.abs(text.center() - day.center()) < halfColumn
                        && text.end() - text.start() < halfColumn * 2)
                .sorted(Comparator.comparingDouble(Text::y).thenComparingDouble(Text::start))
                .map(text -> HOT_POT_MARK.matcher(text.value()).replaceFirst(""))
                .filter(text -> !text.isEmpty()
                        && !text.startsWith("·")
                        && !CLOSED.matcher(text).find())
                .forEach(text -> {
                    // 대표 메뉴가 길면 "&라면사리"처럼 다음 줄로 이어진다.
                    if (text.startsWith("&") && !menus.isEmpty()) menus.add(menus.removeLast() + text);
                    else menus.add(text);
                });
        return List.copyOf(menus);
    }

    /** 왼쪽 "중식", "석식" 가운데 세로로 가장 가까운 끼니 */
    private static String time(List<Text> texts, double left, double y) {
        return texts.stream()
                .filter(text -> text.end() < left && text.value().matches("조식|중식|석식"))
                .min(Comparator.comparingDouble(text -> Math.abs(text.y() - y)))
                .map(Text::value)
                .orElse("");
    }

    /** 같은 끼니에 가격이 둘 이상이면 위에서부터 A, B코너다. */
    private static String corner(List<Text> texts, double left, List<Text> prices, int row) {
        String time = time(texts, left, prices.get(row).y());
        List<Text> same = prices.stream()
                .filter(price -> time(texts, left, price.y()).equals(time))
                .toList();
        return same.size() < 2 ? "" : (char) ('A' + same.indexOf(prices.get(row))) + "코너";
    }

    record Text(String value, double start, double end, double y) {
        double center() {
            return (start + end) / 2;
        }
    }
}
