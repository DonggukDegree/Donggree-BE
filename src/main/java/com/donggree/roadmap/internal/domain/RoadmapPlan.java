package com.donggree.roadmap.internal.domain;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 학기별 수강 계획 전체. 화면에서 바꿀 때마다 통째로 저장한다.
 *
 * @param checkedKeys 학생이 직접 확인했다고 표시한 요건 키
 */
public record RoadmapPlan(List<Semester> semesters, List<Course> courses, List<String> checkedKeys) {

    public static final int MAX_SEMESTERS = 20;
    public static final int MAX_COURSES = 150;
    public static final int MAX_CHECKED_KEYS = 100;
    public static final int REGULAR_MAX_CREDITS = 24;
    public static final int SEASONAL_MAX_CREDITS = 6;

    public RoadmapPlan {
        semesters = List.copyOf(semesters);
        courses = List.copyOf(courses);
        checkedKeys = List.copyOf(checkedKeys);
        require(semesters.size() <= MAX_SEMESTERS, "학기가 너무 많습니다");
        require(courses.size() <= MAX_COURSES, "과목이 너무 많습니다");
        require(checkedKeys.size() <= MAX_CHECKED_KEYS, "확인한 요건이 너무 많습니다");
        require(checkedKeys.stream().allMatch(key -> key.length() <= 100), "요건 키가 너무 깁니다");

        Map<String, Integer> creditsBySemester = new HashMap<>();
        for (Semester semester : semesters) {
            require(creditsBySemester.put(semester.id(), 0) == null, "학기가 중복되었습니다");
        }
        Set<String> courseIds = new HashSet<>();
        for (Course course : courses) {
            require(courseIds.add(course.id()), "과목 식별자가 중복되었습니다");
            require(creditsBySemester.containsKey(course.semester()), "계획에 없는 학기입니다");
            int credits = creditsBySemester.merge(course.semester(), course.credits(), Integer::sum);
            require(credits <= maxCredits(course.semester()), "학기에 담을 수 있는 학점을 넘었습니다");
        }
    }

    public static RoadmapPlan empty() {
        return new RoadmapPlan(List.of(), List.of(), List.of());
    }

    static int maxCredits(String semester) {
        return semester.endsWith("-하") || semester.endsWith("-동") ? SEASONAL_MAX_CREDITS : REGULAR_MAX_CREDITS;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }

    /**
     * @param id {@code 2027-1}, {@code 2027-하}, {@code 2027-2}, {@code 2027-동}
     * @param goal 직접 정한 목표 학점. 자동으로 나누면 null
     * @param goalOrder 목표를 직접 정한 순서. 모든 학기를 직접 정하면 가장 오래된 것부터 자동으로 돌아간다.
     * @param added 기본 학기가 아니라 직접 추가한 학기인지 여부
     */
    public record Semester(String id, Integer goal, Integer goalOrder, boolean added) {

        private static final Pattern ID = Pattern.compile("20\\d{2}-[12하동]");

        public Semester {
            require(id != null && ID.matcher(id).matches(), "학기 형식이 올바르지 않습니다");
            require(goal == null || (goal >= 0 && goal <= maxCredits(id)), "목표 학점이 올바르지 않습니다");
        }
    }

    /**
     * @param requirementKey 어느 졸업 요건으로 담았는지 나타내는 키
     * @param alternative 수강신청에 실패하면 들을 과목
     */
    public record Course(
            String id,
            String requirementKey,
            String semester,
            String name,
            String courseCode,
            String alternative,
            int credits,
            boolean english) {

        public static final int NAME_MAX_LENGTH = 50;

        private static final Pattern ID = Pattern.compile("[A-Za-z0-9-]{1,40}");
        private static final Pattern CODE = Pattern.compile("[A-Z0-9]{0,10}");

        public Course {
            name = name == null ? "" : name.strip();
            courseCode = courseCode == null ? "" : courseCode;
            alternative = alternative == null ? "" : alternative.strip();
            require(id != null && ID.matcher(id).matches(), "과목 식별자가 올바르지 않습니다");
            require(requirementKey != null && requirementKey.length() <= 100, "요건 키가 올바르지 않습니다");
            require(name.length() <= NAME_MAX_LENGTH, "과목명이 너무 깁니다");
            require(alternative.length() <= NAME_MAX_LENGTH, "대체 과목명이 너무 깁니다");
            require(CODE.matcher(courseCode).matches(), "학수번호가 올바르지 않습니다");
            require(credits >= 1 && credits <= 4, "학점은 1~4학점이어야 합니다");
        }
    }
}
