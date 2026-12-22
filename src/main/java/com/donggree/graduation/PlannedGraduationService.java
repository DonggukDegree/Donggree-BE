package com.donggree.graduation;

import java.util.List;

/** 다른 모듈에서 회원의 저장 성적표에 계획한 과목을 더해 졸업 요건을 판정하기 위한 공개 인터페이스. 결과를 저장하지 않는다. */
public interface PlannedGraduationService {

    /** 성적표나 적용할 졸업 요건이 없으면 학업 리포트와 같은 404를 던진다. */
    PlannedGraduationView evaluate(Long memberId, List<PlannedCourse> courses);
}
