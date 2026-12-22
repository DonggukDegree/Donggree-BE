package com.donggree.graduation;

import com.donggree.curriculum.CourseType;
import java.util.Arrays;
import java.util.List;

/**
 * 남은 졸업 요건 하나를 가리키는 키. 성적표를 다시 올려 요건이 사라져도 계획에 담은 과목의 이수구분·영역을 알 수 있게 값을 키에 담는다.
 *
 * <ul>
 *   <li>{@code required:FIRST_MAJOR:CSE4066}: 필수 과목
 *   <li>{@code area:COMMON_GENERAL:리더십}: 영역 최소 학점(여러 영역 합산이면 {@code 수학|과학})
 *   <li>{@code free:FIRST_MAJOR}: 이수구분만 정한 과목
 * </ul>
 */
public record RequirementKey(Kind kind, CourseType courseType, String detail) {

    private static final String AREA_SEPARATOR = "|";

    public enum Kind {
        REQUIRED,
        AREA,
        FREE
    }

    public static RequirementKey required(CourseType courseType, String courseCode) {
        return new RequirementKey(Kind.REQUIRED, courseType, courseCode);
    }

    public static RequirementKey area(CourseType courseType, List<String> areaNames) {
        return new RequirementKey(Kind.AREA, courseType, String.join(AREA_SEPARATOR, areaNames));
    }

    public static RequirementKey free(CourseType courseType) {
        return new RequirementKey(Kind.FREE, courseType, null);
    }

    /** @throws IllegalArgumentException 형식이 다르거나 없는 이수구분인 경우 */
    public static RequirementKey parse(String value) {
        String[] parts = value == null ? new String[0] : value.split(":", 3);
        Kind kind = Arrays.stream(Kind.values())
                .filter(candidate ->
                        parts.length > 0 && candidate.name().toLowerCase().equals(parts[0]))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("요건 키 형식이 올바르지 않습니다"));
        boolean hasDetail = parts.length == 3 && !parts[2].isBlank();
        if (parts.length < 2 || hasDetail == (kind == Kind.FREE) || (kind == Kind.FREE && parts.length != 2)) {
            throw new IllegalArgumentException("요건 키 형식이 올바르지 않습니다");
        }
        return new RequirementKey(kind, CourseType.valueOf(parts[1]), hasDetail ? parts[2] : null);
    }

    public String value() {
        String prefix = kind.name().toLowerCase() + ":" + courseType.name();
        return detail == null ? prefix : prefix + ":" + detail;
    }

    public List<String> areaNames() {
        return kind == Kind.AREA ? List.of(detail.split("\\|")) : List.of();
    }
}
