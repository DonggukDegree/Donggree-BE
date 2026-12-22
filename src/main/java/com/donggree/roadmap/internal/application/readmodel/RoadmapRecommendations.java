package com.donggree.roadmap.internal.application.readmodel;

import java.util.List;

/**
 * 학기 순서별 추천 과목.
 *
 * @param departmentName 학과명. 알 수 없으면 null
 * @param nextSemesterNumber 회원이 다음에 등록할 정규학기의 순서(1부터)
 */
public record RoadmapRecommendations(String departmentName, int nextSemesterNumber, List<Semester> semesters) {

    /**
     * 3명 이상 들은 과목이 하나도 없는 학기는 목록에 없다.
     *
     * @param courses 많이 들은 순. 많이 들은 과목을 회원이 모두 이수했으면 빈 목록이다. 인원수는 알리지 않는다.
     */
    public record Semester(int number, List<Course> courses) {}

    /** @param requirementKey 이 과목을 담을 졸업 요건 */
    public record Course(String courseCode, String name, int credits, String requirementKey) {}
}
