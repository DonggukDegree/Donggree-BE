package com.donggree.transcript;

import java.util.List;

/**
 * 재학생 성적표와 탈퇴 회원의 익명 수강 기록을 합쳐 학기 순서별로 많이 들은 과목을 찾는다.
 * 한 과목은 같은 순서의 학기에 3명 이상 들었을 때만 나오며, 요청한 회원의 기록은 세지 않는다. 학기 순서, 많이 들은 순으로 준다.
 */
public interface CourseTrendLookupService {

    /**
     * 같은 주전공 학생이 들은 과목. 복수전공, 교직, 나노디그리 과목은 빼고 센다.
     * 학과명이 같거나 전공 과목이 대부분 겹치는 학과는 개편 전후의 같은 학과로 보고 함께 센다.
     * 학수번호가 달라도 과목명이 같으면 한 과목으로 세고, 번호는 요청한 학과에서 최근에 쓴 것을 준다.
     *
     * @param sinceYear 이 해 1학기부터 들은 기록만 센다.
     * @param fromSemesterNumber 이 순서의 학기부터 찾는다.
     */
    List<CourseTrendView> findDepartmentTrends(Long memberId, Long departmentId, int sinceYear, int fromSemesterNumber);
}
