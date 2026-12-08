package com.donggree.graduation.internal.domain.evaluation;
/**
 * 판정과 이수 현황 조립에 필요한 수강 사실. 다른 모듈의 DTO를 보관하지 않는다.
 * grade는 성적 원시값(A+ ... F, P, NP)으로 판정에는 쓰지 않고 영역별 상세 표시에만 사용한다.
 */
public record EvaluationCourse(
        String semester,
        String courseCode,
        String courseTypeName,
        String pdfAreaName,
        String courseName,
        int credits,
        boolean passed,
        String grade) {

    /** 성적 표시를 도입하기 전 호출부와 테스트 픽스처의 호환성 유지용 생성자. */
    public EvaluationCourse(
            String semester,
            String courseCode,
            String courseTypeName,
            String pdfAreaName,
            String courseName,
            int credits,
            boolean passed) {
        this(semester, courseCode, courseTypeName, pdfAreaName, courseName, credits, passed, null);
    }
}
