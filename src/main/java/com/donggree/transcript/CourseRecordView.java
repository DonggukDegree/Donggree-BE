package com.donggree.transcript;

/**
 * transcript 모듈 외부에 수강 이력 데이터를 노출하기 위한 공개 읽기 전용 DTO.
 * passed는 내부 Grade enum 노출 없이 이수 여부를 전달한다 (F·NP = false, 나머지 = true).
 * courseTypeName은 PDF 원시값(공교, 학기, 전공, 복수1, 복수2, 일교 등) — course_classification 미등록 과목의 courseType 추론에 사용한다.
 * pdfAreaName은 PDF 원시값(기초, 전문, 동국 등) — course_classification 미등록 과목의 areaName 표시 fallback에 사용한다.
 * courseTypeChosen은 졸업 요건 기준 학과를 바꾼 뒤 이수구분이 달라진 과목이면 true — 등록 분류보다 courseTypeName을 먼저 따른다.
 * grade는 성적 원시값(A+, A0, ... F, P, NP) — 영역별 상세의 성적 보기와 이수구분 평점 표시에만 사용한다.
 */
public record CourseRecordView(
        String semester,
        String courseCode,
        String courseTypeName,
        String pdfAreaName,
        String courseName,
        int credits,
        boolean passed,
        boolean retake,
        String grade,
        boolean courseTypeChosen) {

    /** 이수구분 직접 선택을 도입하기 전 호출부와 테스트 픽스처의 호환성 유지용 생성자. */
    public CourseRecordView(
            String semester,
            String courseCode,
            String courseTypeName,
            String pdfAreaName,
            String courseName,
            int credits,
            boolean passed,
            boolean retake,
            String grade) {
        this(semester, courseCode, courseTypeName, pdfAreaName, courseName, credits, passed, retake, grade, false);
    }

    /** 성적 표시를 도입하기 전 호출부와 테스트 픽스처의 호환성 유지용 생성자. */
    public CourseRecordView(
            String semester,
            String courseCode,
            String courseTypeName,
            String pdfAreaName,
            String courseName,
            int credits,
            boolean passed,
            boolean retake) {
        this(semester, courseCode, courseTypeName, pdfAreaName, courseName, credits, passed, retake, null, false);
    }
}
