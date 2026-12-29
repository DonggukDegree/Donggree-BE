package com.donggree.mandalart.internal.domain;

import java.util.List;

/** 중앙 연도와 바깥 묶음의 제목은 저장하지 않고 목표에서 파생한다. */
public record Plan(String theme, String font, List<List<String>> goals, List<Boolean> done) {
    public Plan {
        if (theme == null
                || !List.of("white", "blue", "red", "green", "pink", "mono", "ako")
                        .contains(theme)
                || font == null
                || !List.of("hand", "sans", "serif", "round", "pen").contains(font)
                || goals == null
                || goals.size() != 8
                || done == null
                || done.size() != 64
                || done.stream().anyMatch(java.util.Objects::isNull)) throw new IllegalArgumentException();
        for (int i = 0; i < 8; i++) {
            var group = goals.get(i);
            if (group == null || group.size() != 9) throw new IllegalArgumentException();
            for (int j = 0; j < 9; j++) {
                String value = group.get(j);
                if (value == null
                        || value.length() > (j == 0 ? 10 : 16)
                        || value.codePoints()
                                .anyMatch(cp ->
                                        Character.isISOControl(cp) || Character.getType(cp) == Character.SURROGATE))
                    throw new IllegalArgumentException();
                if (j > 0 && done.get(i * 8 + j - 1) && value.isBlank()) throw new IllegalArgumentException();
            }
        }
        goals = goals.stream().map(List::copyOf).toList();
        done = List.copyOf(done);
    }
}
