package com.donggree.graduation.internal.application.exception;

/**
 * 졸업 리포트를 판정할 수 없는 세부 사유. 오류 코드(GRADUATION404_2)와 HTTP 상태는 그대로 두고 응답 result로만 구분한다.
 * 성적표 저장은 이미 끝난 상태이므로 화면은 저장 실패가 아닌 판정 불가로 안내한다.
 */
public enum ReportUnavailableReason {
    /** PDF의 주전공 학과를 등록된 학과와 연결하지 못함 */
    DEPARTMENT_UNRESOLVED,
    /** 학과는 연결됐으나 그 학과·적용 입학년도·공학인증 조건의 활성 졸업 요건 세트가 없음 */
    REQUIREMENT_SET_MISSING,
}
