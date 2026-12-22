package com.donggree.graduation;

/**
 * 성적표가 없는 신입생의 판정 입력. 이수한 과목이 없는 것으로 본다.
 *
 * @param departmentId 신입생이 고른 학과
 */
public record NewStudent(int admissionYear, Long departmentId) {}
