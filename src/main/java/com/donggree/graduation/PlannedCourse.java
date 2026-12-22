package com.donggree.graduation;

/**
 * 앞으로 들을 과목. 저장 성적표에 더해 졸업 요건을 미리 판정할 때 쓴다.
 *
 * @param id 결과를 과목에 다시 연결할 식별자
 * @param semester {@code 2027-1}, {@code 2027-하}, {@code 2027-2}, {@code 2027-동}
 * @param courseCode 모르면 null. 필수 과목은 요건 키의 학수번호를 쓴다.
 */
public record PlannedCourse(
        String id, String semester, RequirementKey requirement, String courseCode, int credits, boolean english) {}
