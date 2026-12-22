package com.donggree.graduation.internal.application.query;

import com.donggree.curriculum.CourseClassificationView;
import com.donggree.curriculum.CourseType;
import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.graduation.NewStudent;
import com.donggree.graduation.PlannedCourse;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.graduation.PlannedGraduationView.Check;
import com.donggree.graduation.PlannedGraduationView.CodeStatus;
import com.donggree.graduation.PlannedGraduationView.CourseResult;
import com.donggree.graduation.PlannedGraduationView.Group;
import com.donggree.graduation.PlannedGraduationView.Item;
import com.donggree.graduation.RequirementKey;
import com.donggree.graduation.RequirementKey.Kind;
import com.donggree.graduation.internal.application.evaluation.EvaluationInputMapper;
import com.donggree.graduation.internal.application.query.GraduationQueryService.ReportEvaluation;
import com.donggree.graduation.internal.application.report.PlannedRequirementAssembler;
import com.donggree.graduation.internal.application.report.PlannedRequirementAssembler.Requirements;
import com.donggree.graduation.internal.domain.RuleResult;
import com.donggree.graduation.internal.domain.evaluation.EvaluationContext;
import com.donggree.graduation.internal.domain.rule.RuleConfiguration;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.TranscriptView;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 계획한 과목을 이수한 것으로 보고 학업 리포트와 같은 판정기로 다시 판정한다. 판정 규칙을 따로 두지 않아 리포트와 기준이 어긋나지 않는다.
 * 평점·논문 심사처럼 과목을 들어도 알 수 없는 값은 저장 성적표 값을 그대로 쓴다.
 */
@Service
@RequiredArgsConstructor
public class PlannedGraduationQueryService implements PlannedGraduationService {

    /** 학수번호를 모르는 계획 과목에 붙이는 임시 번호. 실제 학수번호와 겹치지 않는다. */
    private static final String PLANNED_CODE_PREFIX = "#PLAN-";

    private static final String ENGLISH_MARK = "<영어>";
    private static final String ENGLISH_PASS_KEY = "english-pass";
    private static final String EXPERIMENT = "실험";
    private static final String INTRODUCTION = "개론";

    private final GraduationQueryService graduationQueryService;
    private final CurriculumLookupService curriculumLookupService;
    private final PlannedRequirementAssembler assembler;
    private final EvaluationInputMapper inputMapper;

    @Override
    public PlannedGraduationView evaluate(Long memberId, List<PlannedCourse> courses) {
        return evaluate(graduationQueryService.findTranscript(memberId), courses);
    }

    @Override
    public PlannedGraduationView evaluate(NewStudent student, List<PlannedCourse> courses) {
        return evaluate(emptyTranscript(student), courses);
    }

    private PlannedGraduationView evaluate(TranscriptView transcript, List<PlannedCourse> courses) {
        ReportEvaluation current = graduationQueryService.evaluateTranscript(transcript, Map.of());
        List<GraduationRuleView> rules = current.rules();
        Map<String, CourseClassificationView> registered = registeredClassifications(
                transcript,
                rules,
                courses.stream()
                        .map(PlannedGraduationQueryService::courseCode)
                        .filter(code -> code != null)
                        .toList());
        Requirements requirements = assembler.assemble(
                rules, current.results(), current.context(), EvaluationInputMapper.classifications(registered));

        Map<String, String> representatives = assembler.representativeCodes(rules);
        List<ResolvedCourse> resolved = resolve(transcript, courses, representatives);
        List<ResolvedCourse> counted =
                resolved.stream().filter(ResolvedCourse::counted).toList();
        ReportEvaluation planned = graduationQueryService.evaluateTranscript(
                withPlannedCourses(transcript, counted), plannedClassifications(counted, registered));

        List<Check> checks = new ArrayList<>(assembler.checks(requirements.checkRules(), planned.results()));
        if (Boolean.FALSE.equals(transcript.englishPassResult())) {
            checks.add(new Check(ENGLISH_PASS_KEY, "외국어패스를 충족해야 합니다.", false));
        }
        Set<String> requiredCodes = new HashSet<>();
        requirements.groups().stream()
                .flatMap(group -> group.items().stream())
                .map(Item::key)
                .map(RequirementKey::parse)
                .filter(key -> key.kind() == Kind.REQUIRED)
                .forEach(key -> requiredCodes.add(key.detail()));
        List<String> mentionedCodes = assembler.mentionedCodes(rules);
        List<GraduationRuleView> brokenRules = rules.stream()
                .filter(rule -> satisfied(rule, current.results()) && !satisfied(rule, planned.results()))
                .toList();
        List<CourseResult> results = resolved.stream()
                .map(course -> new CourseResult(
                        course.source().id(),
                        codeStatus(
                                course, registered, representatives, requiredCodes, mentionedCodes, planned.context()),
                        classifiedAs(course, registered),
                        warnings(course, brokenRules, registered, planned.context())))
                .toList();

        int targetCredits = rules.stream()
                .filter(rule -> "TOTAL_CREDITS".equals(rule.typeName()))
                .findFirst()
                .map(rule -> inputMapper
                        .rule(rule)
                        .configuration(RuleConfiguration.TotalCredits.class)
                        .minCredits())
                .orElse(130);
        return new PlannedGraduationView(
                transcript.totalCredits(),
                targetCredits,
                requirements.groups(),
                List.copyOf(checks),
                results,
                current.accuracyWarning());
    }

    @Override
    public Map<String, String> findRequirementKeys(Long memberId, List<CourseCandidate> courses) {
        return findRequirementKeys(graduationQueryService.findTranscript(memberId), courses);
    }

    @Override
    public Map<String, String> findRequirementKeys(NewStudent student, List<CourseCandidate> courses) {
        return findRequirementKeys(emptyTranscript(student), courses);
    }

    private Map<String, String> findRequirementKeys(TranscriptView transcript, List<CourseCandidate> courses) {
        ReportEvaluation current = graduationQueryService.evaluateTranscript(transcript, Map.of());
        List<GraduationRuleView> rules = current.rules();
        Map<String, CourseClassificationView> registered = registeredClassifications(
                transcript,
                rules,
                courses.stream().map(CourseCandidate::courseCode).toList());
        List<Group> groups = assembler
                .assemble(
                        rules, current.results(), current.context(), EvaluationInputMapper.classifications(registered))
                .groups();
        Map<String, String> representatives = assembler.representativeCodes(rules);
        Set<String> completed = completedCodes(transcript, representatives);

        Map<String, String> result = new HashMap<>();
        for (CourseCandidate course : courses) {
            String code = course.courseCode();
            String identity = representatives.getOrDefault(code, code);
            if (completed.contains(identity)) continue;
            CourseClassificationView classification = registered.get(code);
            if (classification == null || classification.courseType() == null)
                classification = GraduationQueryService.inferClassification(course.courseTypeName());
            String key = requirementKey(identity, classification, groups);
            if (key != null) result.put(code, key);
        }
        return result;
    }

    /**
     * 아직 아무 과목도 듣지 않은 성적표. 공학인증 여부는 입학 뒤 성적표로 알 수 있으므로 일반과정 요건을 먼저 쓰고, 없으면 심화과정 요건을 쓴다.
     * 영어 레벨을 모르므로 레벨에 따라 달라지는 필수 과목은 성적표가 생긴 뒤에 판정한다.
     */
    private TranscriptView emptyTranscript(NewStudent student) {
        boolean advancedOnly = curriculumLookupService
                        .findActiveRequirementSet(student.departmentId(), student.admissionYear(), false)
                        .isEmpty()
                && curriculumLookupService
                        .findActiveRequirementSet(student.departmentId(), student.admissionYear(), true)
                        .isPresent();
        return new TranscriptView(
                null,
                null,
                student.departmentId(),
                null,
                null,
                null,
                null,
                student.admissionYear(),
                null,
                advancedOnly,
                0,
                BigDecimal.ZERO,
                null,
                true,
                null,
                null,
                false,
                false,
                false,
                false,
                false,
                List.of());
    }

    /** 남은 필수 과목, 그 과목의 영역을 요구하는 가장 좁은 영역 요건, 이수구분 순으로 찾는다. 없는 이수구분이면 null이다. */
    private static String requirementKey(String identity, CourseClassificationView classification, List<Group> groups) {
        for (Group group : groups) {
            for (Item item : group.items()) {
                if (item.kind() == Kind.REQUIRED
                        && RequirementKey.parse(item.key()).detail().equals(identity)) return item.key();
            }
        }
        CourseType courseType = classification.courseType();
        if (courseType == null) return null;
        return groups.stream()
                .filter(group -> group.courseType().equals(courseType.name()))
                .findFirst()
                .map(group -> group.items().stream()
                        .filter(item -> item.kind() == Kind.AREA
                                && classification.areaName() != null
                                && item.areaNames().contains(classification.areaName()))
                        .min(Comparator.comparingInt(item -> item.areaNames().size()))
                        .map(Item::key)
                        .orElseGet(() -> RequirementKey.free(courseType).value()))
                .orElse(null);
    }

    private static Set<String> completedCodes(TranscriptView transcript, Map<String, String> representatives) {
        return transcript.courseRecords().stream()
                .filter(record -> record.passed() && record.courseCode() != null)
                .map(record -> representatives.getOrDefault(record.courseCode(), record.courseCode()))
                .collect(Collectors.toSet());
    }

    private Map<String, CourseClassificationView> registeredClassifications(
            TranscriptView transcript, List<GraduationRuleView> rules, List<String> courseCodes) {
        List<String> codes = Stream.of(
                        assembler.requiredCodes(rules).stream(),
                        courseCodes.stream(),
                        transcript.courseRecords().stream()
                                .map(CourseRecordView::courseCode)
                                .filter(code -> code != null))
                .flatMap(stream -> stream)
                .distinct()
                .toList();
        return curriculumLookupService.findCourseClassifications(codes, transcript.admissionYear());
    }

    /**
     * 이미 이수했거나, 성적표에 반영된 학기에 담았거나, 계획에 두 번 담은 과목은 학점과 판정에 더하지 않는다.
     * 같은 과목을 필수와 다른 요건에 모두 담으면 필수 쪽을 센다.
     */
    private static List<ResolvedCourse> resolve(
            TranscriptView transcript, List<PlannedCourse> courses, Map<String, String> representatives) {
        Set<String> completed = completedCodes(transcript, representatives);
        int lastRecordedSemester = transcript.courseRecords().stream()
                .mapToInt(record -> semesterOrder(record.semester()))
                .max()
                .orElse(0);
        Map<Integer, ResolvedCourse> result = new TreeMap<>();
        Set<String> plannedCodes = new HashSet<>();
        for (boolean required : List.of(true, false)) {
            for (int index = 0; index < courses.size(); index++) {
                PlannedCourse course = courses.get(index);
                if ((course.requirement().kind() == Kind.REQUIRED) != required) continue;
                String code = courseCode(course);
                String identity = code == null ? null : representatives.getOrDefault(code, code);
                CodeStatus excluded = null;
                if (identity != null && completed.contains(identity)) excluded = CodeStatus.COMPLETED;
                else if (semesterOrder(course.semester()) <= lastRecordedSemester)
                    excluded = CodeStatus.SEMESTER_COMPLETED;
                else if (identity != null && !plannedCodes.add(identity)) excluded = CodeStatus.DUPLICATED;
                String evaluationCode = code == null ? PLANNED_CODE_PREFIX + index : code;
                result.put(index, new ResolvedCourse(course, code, evaluationCode, excluded));
            }
        }
        return List.copyOf(result.values());
    }

    /** 1학기, 여름, 2학기, 겨울 순서. 학기를 알 수 없는 기록(공통 등)은 0이다. */
    private static int semesterOrder(String semester) {
        if (semester == null || !semester.matches("\\d{4}-.+")) return 0;
        int term =
                switch (semester.substring(5)) {
                    case "1" -> 1;
                    case "하", "여름" -> 2;
                    case "2" -> 3;
                    case "동", "겨울" -> 4;
                    default -> 0;
                };
        return term == 0 ? 0 : Integer.parseInt(semester.substring(0, 4)) * 10 + term;
    }

    private static String courseCode(PlannedCourse course) {
        if (course.requirement().kind() == Kind.REQUIRED)
            return course.requirement().detail();
        return course.courseCode() == null || course.courseCode().isBlank() ? null : course.courseCode();
    }

    /** 등록 분류가 있으면 실제 판정과 같이 그 분류를 따르고, 없으면 학생이 담은 요건의 이수구분·영역으로 본다. */
    private static Map<String, CourseClassificationView> plannedClassifications(
            List<ResolvedCourse> courses, Map<String, CourseClassificationView> registered) {
        Map<String, CourseClassificationView> result = new HashMap<>();
        for (ResolvedCourse course : courses) {
            if (registered.containsKey(course.evaluationCode())) continue;
            RequirementKey requirement = course.source().requirement();
            String areaName = requirement.areaNames().stream().findFirst().orElse(null);
            result.put(
                    course.evaluationCode(),
                    new CourseClassificationView(requirement.courseType(), areaName, null, null));
        }
        return result;
    }

    private static TranscriptView withPlannedCourses(TranscriptView source, List<ResolvedCourse> courses) {
        List<CourseRecordView> records = new ArrayList<>(source.courseRecords());
        int plannedCredits = 0;
        for (ResolvedCourse course : courses) {
            PlannedCourse planned = course.source();
            plannedCredits += planned.credits();
            records.add(new CourseRecordView(
                    evaluationSemester(planned.semester()),
                    course.evaluationCode(),
                    courseTypeName(planned.requirement().courseType()),
                    null,
                    planned.english() ? ENGLISH_MARK : "",
                    planned.credits(),
                    true,
                    false));
        }
        return new TranscriptView(
                source.id(),
                source.memberId(),
                source.departmentId(),
                source.dualMajor1Id(),
                source.dualMajor2Id(),
                source.subMajor1Id(),
                source.subMajor2Id(),
                source.admissionYear(),
                source.studentType(),
                source.engineeringCertified(),
                source.totalCredits() + plannedCredits,
                source.gpa(),
                source.englishLevel(),
                source.englishCourseTarget(),
                source.completedEnglishResult(),
                source.englishPassResult(),
                source.thesisStatus(),
                source.dualMajor1ThesisStatus(),
                source.transfer(),
                source.dualMajorDeclared(),
                source.unresolvedAdditionalMajor(),
                records,
                source.majorGpa(),
                source.teachingAptitudeCount(),
                source.teachingCredits(),
                source.teachingGpa());
    }

    /**
     * 겨울 계절학기는 2학기 뒤, 다음 해 1학기 앞이다. 성적표 판정의 학기 순서는 여름과 겨울을 모두 1·2학기 사이로 보므로,
     * 계획한 겨울 계절학기만 다음 해 1학기 바로 앞 순서가 되는 값으로 바꿔 선이수 순서를 바르게 비교한다.
     */
    static String evaluationSemester(String semester) {
        if (!semester.endsWith("-동")) return semester;
        return (Integer.parseInt(semester.substring(0, 4)) + 1) + "-0";
    }

    /** 성적표 PDF의 이수구분 원문. 복수전공 규칙은 이 값으로 과목을 고른다. */
    private static String courseTypeName(CourseType courseType) {
        return switch (courseType) {
            case COMMON_GENERAL -> "공교";
            case ACADEMIC_FOUNDATION -> "학기";
            case FIRST_MAJOR -> "전공";
            case SECOND_MAJOR -> "복수1";
            case LIBERAL_ARTS -> "일교";
        };
    }

    private static CodeStatus codeStatus(
            ResolvedCourse course,
            Map<String, CourseClassificationView> registered,
            Map<String, String> representatives,
            Set<String> requiredCodes,
            List<String> mentionedCodes,
            EvaluationContext context) {
        if (course.excluded() != null) return course.excluded();
        if (course.courseCode() == null) return CodeStatus.NONE;
        if (course.source().requirement().kind() == Kind.REQUIRED) return CodeStatus.CONFIRMED;
        if (requiredCodes.contains(representatives.getOrDefault(course.courseCode(), course.courseCode())))
            return CodeStatus.REQUIRED_COURSE;
        if (classifiedAs(course, registered) != null) return CodeStatus.OTHER_TYPE;
        // 영역 요건에 담았는데 등록 분류에 영역이 없으면 그 영역으로 확인된 것이 아니다.
        CourseClassificationView classification = registered.get(course.courseCode());
        if (classification != null
                && classification.areaName() == null
                && course.source().requirement().kind() == Kind.AREA) return CodeStatus.UNREGISTERED;
        boolean known = classification != null || context.codeMatchesAny(course.courseCode(), mentionedCodes);
        return known ? CodeStatus.CONFIRMED : CodeStatus.UNREGISTERED;
    }

    /** 담은 이수구분이나 영역이 등록 분류와 다르면 등록 분류의 이름. 복수전공 과목은 학수번호의 원래 분류와 달라도 된다. */
    private static String classifiedAs(ResolvedCourse course, Map<String, CourseClassificationView> registered) {
        CourseClassificationView classification = registered.get(course.evaluationCode());
        RequirementKey requirement = course.source().requirement();
        if (classification == null
                || classification.courseType() == null
                || requirement.kind() == Kind.REQUIRED
                || requirement.courseType() == CourseType.SECOND_MAJOR) return null;
        if (classification.courseType() != requirement.courseType())
            return PlannedRequirementAssembler.groupName(classification.courseType());
        boolean otherArea = requirement.kind() == Kind.AREA
                && classification.areaName() != null
                && !requirement.areaNames().contains(classification.areaName());
        return otherArea ? classification.areaName() : null;
    }

    private List<String> warnings(
            ResolvedCourse course,
            List<GraduationRuleView> brokenRules,
            Map<String, CourseClassificationView> registered,
            EvaluationContext context) {
        if (!course.counted() || course.courseCode() == null) return List.of();
        Set<String> result = new LinkedHashSet<>();
        for (GraduationRuleView rule : brokenRules) {
            boolean related =
                    switch (rule.typeName()) {
                        case "PREREQUISITE" -> context.codeMatchesAny(
                                course.courseCode(),
                                inputMapper
                                        .rule(rule)
                                        .configuration(RuleConfiguration.Prerequisite.class)
                                        .targetCourseCodes());
                        case "SCIENCE_CONFLICT" -> hasScienceConflict(course, registered, context);
                        default -> false;
                    };
            if (related) result.add(rule.ruleName());
        }
        return List.copyOf(result);
    }

    private static boolean hasScienceConflict(
            ResolvedCourse course, Map<String, CourseClassificationView> registered, EvaluationContext context) {
        CourseClassificationView own = registered.get(course.courseCode());
        if (own == null || own.subjectDomain() == null) return false;
        String opposite = EXPERIMENT.equals(own.subCategory())
                ? INTRODUCTION
                : INTRODUCTION.equals(own.subCategory()) ? EXPERIMENT : null;
        return opposite != null
                && context.getPassedCourses().stream()
                        .map(record -> registered.get(record.courseCode()))
                        .anyMatch(other -> other != null
                                && opposite.equals(other.subCategory())
                                && own.subjectDomain().equals(other.subjectDomain()));
    }

    private static boolean satisfied(GraduationRuleView rule, Map<Long, RuleResult> results) {
        RuleResult result = results.get(rule.id());
        return result != null && result.satisfied();
    }

    /**
     * @param courseCode 확인할 학수번호. 적지 않았으면 null
     * @param evaluationCode 판정에 쓰는 번호. 학수번호를 모르면 임시 번호
     * @param excluded 학점에 더하지 않는 이유. 더하면 null
     */
    private record ResolvedCourse(PlannedCourse source, String courseCode, String evaluationCode, CodeStatus excluded) {
        boolean counted() {
            return excluded == null;
        }
    }
}
