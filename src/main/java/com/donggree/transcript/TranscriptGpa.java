package com.donggree.transcript;

import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.GpaCalculator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * 다른 모듈이 성적 원시값으로 평점 평균을 계산할 때 쓰는 공개 진입점.
 * 성적표 전체·전공 평점과 같은 가중평균·반올림 기준(P·NP 제외, F 포함, 소수 둘째 자리)을 적용한다.
 */
public final class TranscriptGpa {
    private TranscriptGpa() {}

    /** 성적을 알 수 없는 기록은 제외한다. 평가 가능한 학점이 없으면 null을 반환한다. */
    public static <T> BigDecimal calculate(
            List<T> records, ToIntFunction<T> creditsOf, Function<T, String> gradeValueOf) {
        List<T> graded = records.stream()
                .filter(record -> toGrade(gradeValueOf.apply(record)) != null)
                .toList();
        return GpaCalculator.calculate(
                graded, creditsOf, record -> Objects.requireNonNull(toGrade(gradeValueOf.apply(record))));
    }

    private static Grade toGrade(String value) {
        if (value == null) return null;
        try {
            return Grade.fromValue(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
