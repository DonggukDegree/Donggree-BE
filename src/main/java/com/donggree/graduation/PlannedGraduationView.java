package com.donggree.graduation;

import java.util.List;

/**
 * 저장 성적표 기준의 남은 요건과, 계획한 과목을 더했을 때의 판정 결과.
 *
 * @param groups 성적표만으로 계산한 이수구분별 남은 요건. 계획은 반영하지 않는다.
 * @param checks 과목을 담는 것만으로 알 수 없는 미충족 요건. 계획으로 충족이 확인되면 satisfied가 true다.
 * @param courses 계획한 과목별 학수번호 확인 결과와 어긋난 규칙
 * @param accuracyWarning 복수전공 2, 부전공, 편입 등 판정에 빠진 요건이 있을 수 있는지 여부
 */
public record PlannedGraduationView(
        int earnedCredits,
        int targetCredits,
        List<Group> groups,
        List<Check> checks,
        List<CourseResult> courses,
        boolean accuracyWarning) {

    public record Group(String courseType, String name, int remainingCredits, List<Item> items) {}

    /**
     * @param remainingCredits 영역 요건의 부족 학점. 필수 과목은 규칙에 학점이 없어 0이다.
     * @param areaNames 이 요건에 학점이 쌓이는 영역. 모르면 빈 목록
     * @param prerequisiteKeys 먼저 들어야 하는, 아직 이수하지 않은 필수 과목의 요건 키
     */
    public record Item(
            String key,
            RequirementKey.Kind kind,
            String name,
            int remainingCredits,
            List<String> areaNames,
            List<String> prerequisiteKeys) {}

    public record Check(String key, String name, boolean satisfied) {}

    public record CourseResult(String id, CodeStatus codeStatus, String classifiedAs, List<String> warnings) {}

    public enum CodeStatus {
        /** 학수번호를 적지 않음 */
        NONE,
        /** 과목 분류나 졸업 규칙에 있는 학수번호 */
        CONFIRMED,
        /** 등록된 분류와 규칙에서 찾지 못한 학수번호. 대부분의 전공 선택 과목이 해당한다. */
        UNREGISTERED,
        /** 담은 이수구분이나 영역과 다른 과목 */
        OTHER_TYPE,
        /** 남은 필수 과목을 다른 요건에 담음 */
        REQUIRED_COURSE,
        /** 이미 이수한 과목. 학점을 다시 더하지 않는다. */
        COMPLETED,
        /** 성적표에 이미 반영된 학기에 담은 과목. 실제 결과가 성적표에 있으므로 계획은 세지 않는다. */
        SEMESTER_COMPLETED,
        /** 계획에 먼저 담은 과목과 같음. 학점을 다시 더하지 않는다. */
        DUPLICATED
    }
}
