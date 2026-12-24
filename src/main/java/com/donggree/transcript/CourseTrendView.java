package com.donggree.transcript;

/**
 * 여러 학생이 같은 순서의 학기에 들은 과목. 개인정보를 지키려고 인원수와 성적은 담지 않고, 많이 들은 순서만 목록 순서로 알린다.
 *
 * @param semesterNumber 몇 번째 정규학기에 들었는지(휴학과 계절학기는 세지 않음)
 * @param courseTypeName 성적표 PDF의 이수구분 원문 중 가장 많은 값
 */
public record CourseTrendView(
        int semesterNumber, String courseCode, String courseName, String courseTypeName, int credits) {}
