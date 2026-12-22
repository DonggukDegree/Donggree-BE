package com.donggree.transcript;

import java.util.List;

/**
 * 재학생 성적표와 탈퇴 회원의 익명 수강 기록을 합쳐 학기 순서별로 많이 들은 과목을 찾는다.
 * 한 과목은 같은 순서의 학기에 3명 이상 들었을 때만 나오며, 요청한 회원의 기록은 세지 않는다. 학기 순서, 많이 들은 순으로 준다.
 */
public interface CourseTrendLookupService {

    /**
     * 같은 주전공 학생이 들은 과목. 복수전공, 교직, 나노디그리 과목은 빼고 센다.
     *
     * @param sinceYear 이 해 1학기부터 들은 기록만 센다.
     * @param fromSemesterNumber 이 순서의 학기부터 찾는다.
     */
    List<CourseTrendView> findDepartmentTrends(Long memberId, Long departmentId, int sinceYear, int fromSemesterNumber);
}
