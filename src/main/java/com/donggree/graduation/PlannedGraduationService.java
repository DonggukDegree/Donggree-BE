package com.donggree.graduation;

import java.util.List;
import java.util.Map;

/** 다른 모듈에서 회원의 저장 성적표에 계획한 과목을 더해 졸업 요건을 판정하기 위한 공개 인터페이스. 결과를 저장하지 않는다. */
public interface PlannedGraduationService {

    /** 성적표나 적용할 졸업 요건이 없으면 학업 리포트와 같은 404를 던진다. */
    PlannedGraduationView evaluate(Long memberId, List<PlannedCourse> courses);

    /** 성적표가 없는 신입생이 고른 학과의 졸업 요건으로 판정한다. 적용할 졸업 요건이 없으면 학업 리포트와 같은 404를 던진다. */
    PlannedGraduationView evaluate(NewStudent student, List<PlannedCourse> courses);

    /**
     * 과목마다 저장 성적표 기준으로 어느 요건에 담으면 되는지 찾는다. 이미 이수한 과목과 담을 요건이 없는 과목은 결과에 없다.
     *
     * @return 학수번호별 요건 키({@link RequirementKey#value()})
     */
    Map<String, String> findRequirementKeys(Long memberId, List<CourseCandidate> courses);

    /** {@link #findRequirementKeys(Long, List)}와 같되, 성적표가 없는 신입생이 고른 학과의 졸업 요건에서 찾는다. */
    Map<String, String> findRequirementKeys(NewStudent student, List<CourseCandidate> courses);

    /** @param courseTypeName 성적표 PDF의 이수구분 원문. 등록 분류가 없는 과목의 이수구분을 정할 때 쓴다. */
    record CourseCandidate(String courseCode, String courseTypeName) {}
}
