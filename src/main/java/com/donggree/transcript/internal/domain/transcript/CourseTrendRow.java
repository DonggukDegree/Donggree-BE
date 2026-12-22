package com.donggree.transcript.internal.domain.transcript;

/** 학기 순서별 과목 집계 한 줄. 인원수는 정렬과 최소 인원 확인에만 쓰고 꺼내지 않는다. */
public interface CourseTrendRow {

    int getSemesterNumber();

    String getCourseCode();

    String getCourseName();

    String getCourseTypeName();

    int getCredits();
}
