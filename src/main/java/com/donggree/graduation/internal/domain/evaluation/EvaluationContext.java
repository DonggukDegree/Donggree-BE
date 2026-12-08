package com.donggree.graduation.internal.domain.evaluation;

import com.donggree.curriculum.CourseType;
import com.donggree.graduation.internal.domain.MajorRole;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 졸업 판정에 필요한 데이터를 묶는 값 객체.
 * transcript 데이터와 courseCode별 분류를 함께 보관하며,
 * evaluator가 자주 사용하는 필터링 연산을 편의 메서드로 제공한다.
 */
public class EvaluationContext {

    private final EvaluationTranscript transcript;
    private final Map<String, CourseClassification> classificationByCourseCode;
    private final MajorRole majorRole;
    private final String secondaryCourseTypeName;
    private final boolean includeAllMajorRoles;

    public EvaluationContext(
            EvaluationTranscript transcript, Map<String, CourseClassification> classificationByCourseCode) {
        this(
                transcript,
                classificationByCourseCode,
                !transcript.hasResolvedDualMajor() ? MajorRole.SINGLE_PRIMARY : MajorRole.DUAL_PRIMARY,
                null,
                false);
    }

    private EvaluationContext(
            EvaluationTranscript transcript,
            Map<String, CourseClassification> classificationByCourseCode,
            MajorRole majorRole,
            String secondaryCourseTypeName,
            boolean includeAllMajorRoles) {
        this.transcript = transcript;
        this.classificationByCourseCode = Map.copyOf(classificationByCourseCode);
        this.majorRole = majorRole;
        this.secondaryCourseTypeName = secondaryCourseTypeName;
        this.includeAllMajorRoles = includeAllMajorRoles;
    }

    public static EvaluationContext primary(
            EvaluationTranscript transcript,
            Map<String, CourseClassification> classificationByCourseCode,
            MajorRole majorRole) {
        if (!majorRole.isPrimary()) {
            throw new IllegalArgumentException("주전공 평가에는 주전공 역할이 필요합니다.");
        }
        return new EvaluationContext(transcript, classificationByCourseCode, majorRole, null, false);
    }

    public static EvaluationContext secondary(
            EvaluationTranscript transcript,
            Map<String, CourseClassification> classificationByCourseCode,
            String secondaryCourseTypeName) {
        if (!"복수1".equals(secondaryCourseTypeName)) {
            throw new IllegalArgumentException("복수전공 평가에는 복수1 이수구분이 필요합니다.");
        }
        return new EvaluationContext(
                transcript, classificationByCourseCode, MajorRole.SECONDARY, secondaryCourseTypeName, false);
    }

    public static EvaluationContext report(
            EvaluationTranscript transcript, Map<String, CourseClassification> classificationByCourseCode) {
        return new EvaluationContext(transcript, classificationByCourseCode, MajorRole.SINGLE_PRIMARY, null, true);
    }

    public EvaluationTranscript getTranscript() {
        return transcript;
    }

    public CourseClassification getClassification(String courseCode) {
        return classificationByCourseCode.get(courseCode);
    }

    /** 복수1·복수2 과목은 학수번호의 원래 분류와 무관하게 제2전공으로 해석한다. */
    public CourseClassification getClassification(EvaluationCourse record) {
        CourseClassification classification = getClassification(record.courseCode());
        if (!isSecondaryCourseTypeName(record.courseTypeName())) {
            return classification;
        }

        return new CourseClassification(
                CourseType.SECOND_MAJOR,
                classification != null && classification.areaName() != null
                        ? classification.areaName()
                        : record.pdfAreaName(),
                classification == null ? null : classification.subCategory(),
                classification == null ? null : classification.subjectDomain());
    }

    public MajorRole getMajorRole() {
        return majorRole;
    }

    /** 이수 처리된(F·NP 제외) 수강 이력 전체를 반환한다. */
    public List<EvaluationCourse> getPassedCourses() {
        return transcript.courseRecords().stream()
                .filter(EvaluationCourse::passed)
                .filter(this::belongsToEvaluationScope)
                .toList();
    }

    /**
     * 복수전공 학과의 학문기초는 PDF의 복수1 칸에만 기록되지 않는다.
     * 학문기초 규칙은 공통 이수 내역에서도 분류·학수번호로 선택하고,
     * 전공 규칙과 논문 과목 세트의 복수1 제한은 그대로 유지한다. 복수2는 평가 대상이 아니다.
     */
    public List<EvaluationCourse> getPassedCoursesForRule(CourseType ruleCourseType) {
        if (majorRole != MajorRole.SECONDARY || ruleCourseType != CourseType.ACADEMIC_FOUNDATION) {
            return getPassedCourses();
        }
        return getSharedPassedCourses();
    }

    /** 공통교양 필수과목도 공통 이수 내역에서 찾되, 최소학점 규칙의 범위는 변경하지 않는다. */
    public List<EvaluationCourse> getPassedCoursesForRequiredCourse(CourseType ruleCourseType) {
        if (majorRole == MajorRole.SECONDARY && ruleCourseType == CourseType.COMMON_GENERAL) {
            return getSharedPassedCourses();
        }
        return getPassedCoursesForRule(ruleCourseType);
    }

    private List<EvaluationCourse> getSharedPassedCourses() {
        return transcript.courseRecords().stream()
                .filter(EvaluationCourse::passed)
                .filter(record -> !"복수2".equals(record.courseTypeName()))
                .toList();
    }

    /** 특정 courseType의 이수 수강 이력을 반환한다. 분류가 없는 과목은 제외된다. */
    public List<EvaluationCourse> getPassedCoursesByType(CourseType courseType) {
        return getPassedCourses().stream()
                .filter(cr -> {
                    CourseClassification cls = getClassification(cr);
                    return cls != null && cls.courseType() == courseType;
                })
                .toList();
    }

    /**
     * 특정 courseType의 평가 범위 수강 이력을 이수 여부와 무관하게 반환한다. 분류가 없는 과목은 제외된다.
     * 이수구분 평점은 학사 규칙대로 F를 분모에 포함해야 하므로 미이수 과목도 함께 반환한다.
     */
    public List<EvaluationCourse> getGradedCoursesByType(CourseType courseType) {
        return transcript.courseRecords().stream()
                .filter(this::belongsToEvaluationScope)
                .filter(cr -> {
                    CourseClassification cls = getClassification(cr);
                    return cls != null && cls.courseType() == courseType;
                })
                .toList();
    }

    /**
     * 특정 courseType에서 지정한 areaName 목록에 속하는 이수 수강 이력을 반환한다.
     * areaNames가 null이면 영역 제한 없이 해당 courseType 전체를 반환한다.
     */
    public List<EvaluationCourse> getPassedCoursesByTypeAndAreaNames(CourseType courseType, List<String> areaNames) {
        return getPassedCourses().stream()
                .filter(cr -> {
                    CourseClassification cls = getClassification(cr);
                    if (cls == null || cls.courseType() != courseType) return false;
                    return areaNames == null || areaNames.contains(cls.areaName());
                })
                .toList();
    }

    /** ThesisEvaluator에서 사용. 과목명으로 이수 여부를 확인한다. */
    public boolean hasPassedCourseByName(String courseName) {
        return getPassedCourses().stream().anyMatch(cr -> courseName.equals(cr.courseName()));
    }

    /**
     * 주어진 코드 패턴 목록 중 하나라도 이수했는지 확인한다.
     * 단일 코드면 1개짜리 리스트, 동일유사 교과목이면 여러 코드 리스트를 넘긴다.
     * "DAI*" 처럼 '*'로 끝나는 패턴은 prefix 매칭으로 처리한다.
     */
    public boolean hasPassedAnyCourseByCode(List<String> patterns) {
        return getPassedCourses().stream()
                .anyMatch(cr -> cr.courseCode() != null && matchesAny(cr.courseCode(), patterns));
    }

    /** 규칙의 이수구분에 따른 공통 이수 범위를 반영해 학수번호 이수 여부를 확인한다. */
    public boolean hasPassedAnyCourseByCodeForRule(CourseType ruleCourseType, List<String> patterns) {
        return getPassedCoursesForRequiredCourse(ruleCourseType).stream()
                .anyMatch(cr -> cr.courseCode() != null && matchesAny(cr.courseCode(), patterns));
    }

    /**
     * 주어진 학수번호가 코드 패턴 목록 중 하나와 매칭되는지 확인한다.
     * 충족 판정({@link #hasPassedAnyCourseByCode})과 동일한 prefix 매칭 규칙을 사용하므로,
     * 리포트에서 "필수 규칙을 충족시키는 과목"을 일관되게 식별할 수 있다.
     */
    public boolean codeMatchesAny(String courseCode, List<String> patterns) {
        return courseCode != null && patterns != null && matchesAny(courseCode, patterns);
    }

    /**
     * 주어진 코드 패턴 목록 중 가장 이른 이수 학기를 반환한다.
     * 선이수체계 판정 시 이수 순서 비교에 사용한다. prefix 패턴 지원.
     */
    public Optional<String> getEarliestSemesterByAnyCourseCode(List<String> patterns) {
        return getPassedCourses().stream()
                .filter(cr -> cr.courseCode() != null && matchesAny(cr.courseCode(), patterns))
                .map(EvaluationCourse::semester)
                .min(Comparator.comparingInt(EvaluationContext::semesterOrdinal));
    }

    /** '*' 로 끝나면 prefix 매칭, 아니면 exact 매칭. */
    private static boolean matchesAny(String courseCode, List<String> patterns) {
        return patterns.stream()
                .anyMatch(p ->
                        p.endsWith("*") ? courseCode.startsWith(p.substring(0, p.length() - 1)) : courseCode.equals(p));
    }

    private boolean belongsToEvaluationScope(EvaluationCourse record) {
        if (includeAllMajorRoles) return true;
        if (majorRole == MajorRole.SECONDARY) {
            return secondaryCourseTypeName.equals(record.courseTypeName());
        }
        return !isSecondaryCourseTypeName(record.courseTypeName());
    }

    private static boolean isSecondaryCourseTypeName(String courseTypeName) {
        return "복수1".equals(courseTypeName) || "복수2".equals(courseTypeName);
    }

    /** 특정 courseType의 이수 학점 합계를 반환한다. */
    public int getTotalPassedCreditsByType(CourseType courseType) {
        return getPassedCoursesByType(courseType).stream()
                .mapToInt(EvaluationCourse::credits)
                .sum();
    }

    /** 특정 courseType + areaName 목록의 이수 학점 합계를 반환한다. */
    public int getTotalPassedCreditsByTypeAndAreaNames(CourseType courseType, List<String> areaNames) {
        return getPassedCoursesByTypeAndAreaNames(courseType, areaNames).stream()
                .mapToInt(EvaluationCourse::credits)
                .sum();
    }

    /**
     * 학기 문자열을 정수 서수로 변환한다.
     * "YYYY-1" → YYYY*100+1, "YYYY-하/동" → YYYY*100+5, "YYYY-2" → YYYY*100+10
     */
    public static int semesterOrdinal(String semester) {
        if (semester == null) return 0;
        String[] parts = semester.split("-");
        if (parts.length != 2) return 0;
        try {
            int year = Integer.parseInt(parts[0]);
            int term =
                    switch (parts[1]) {
                        case "1" -> 1;
                        case "하", "동" -> 5;
                        case "2" -> 10;
                        default -> 0;
                    };
            return year * 100 + term;
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
