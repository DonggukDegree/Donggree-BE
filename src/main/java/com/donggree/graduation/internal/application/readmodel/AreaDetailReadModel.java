package com.donggree.graduation.internal.application.readmodel;

import java.math.BigDecimal;
import java.util.List;

/**
 * 영역별 이수 현황 조회 결과 읽기 모델.
 * 애그리거트를 거치지 않고 여러 모듈 조회 결과를 응용 계층에서 조립한 읽기 전용 모델이다.
 * areaDetails: courseType 내 areaName별 이수 현황
 * unsatisfiedReasons: 역할별 사유는 제1·제2전공, 역할 옵션 없는 규칙은 기존 이수구분에 표시
 * creditStatus: 해당 courseType 전체 학점 이수 현황
 * gpa: 해당 courseType 수강 이력의 평점 평균(P·NP 제외, F 포함). 계산 가능한 학점이 없으면 null
 */
public record AreaDetailReadModel(
        List<AreaSection> areaDetails, List<String> unsatisfiedReasons, CreditStatus creditStatus, BigDecimal gpa) {

    /** 성적 표시를 도입하기 전 호출부와 테스트 픽스처의 호환성 유지용 생성자. */
    public AreaDetailReadModel(
            List<AreaSection> areaDetails, List<String> unsatisfiedReasons, CreditStatus creditStatus) {
        this(areaDetails, unsatisfiedReasons, creditStatus, null);
    }

    /**
     * targetCredits는 단일 영역 규칙에서만 채워진다.
     * 여러 영역을 합산하는 규칙(ex. MSC 수학+과학 21학점)의 목표학점은 어느 한 영역에 귀속시킬 수 없으므로
     * 해당 영역 섹션의 targetCredits는 0이다. 그 요건은 unsatisfiedReasons에 규칙명으로 노출된다.
     */
    public record AreaSection(
            String areaName, int earnedCredits, int targetCredits, boolean satisfied, List<CourseItem> items) {}

    /**
     * status: SATISFIED(필수 이수), UNSATISFIED(필수 미이수), OPTIONAL(선택 이수)
     * credit: 이수 학점. 미이수 필수 placeholder는 0, 미이수(F·NP) 수강 기록은 수강 학점(영역·탭 이수 학점 합계에는 미포함)
     * detail: title이 alias(소분류명)인 경우 실제 수강 과목명 목록, 단일 과목이면 null
     * grade: 단일 과목의 성적 원시값. 소분류 묶음·미이수 필수 placeholder는 null
     * detailGrades: detail과 같은 순서의 과목별 성적. detail이 null이면 null
     */
    public record CourseItem(
            String title, int credit, String status, List<String> detail, String grade, List<String> detailGrades) {

        /** 성적 표시를 도입하기 전 호출부와 테스트 픽스처의 호환성 유지용 생성자. */
        public CourseItem(String title, int credit, String status, List<String> detail) {
            this(title, credit, status, detail, null, null);
        }
    }

    public record CreditStatus(int earnedCredits, int targetCredits, int remainingCredits) {}
}
