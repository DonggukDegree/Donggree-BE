package com.donggree.graduation.internal.application.query;

import com.donggree.curriculum.CourseClassificationView;
import com.donggree.curriculum.CourseType;
import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.curriculum.RequirementSetView;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.event.GraduationReportViewedEvent;
import com.donggree.graduation.internal.application.evaluation.EvaluationInputMapper;
import com.donggree.graduation.internal.application.exception.GraduationErrorCode;
import com.donggree.graduation.internal.application.exception.ReportUnavailableReason;
import com.donggree.graduation.internal.application.exception.ReportUnavailableResult;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel;
import com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.AdditionalNotice;
import com.donggree.graduation.internal.application.readmodel.ReportPreviewReadModel;
import com.donggree.graduation.internal.application.report.GraduationReportAssembler;
import com.donggree.graduation.internal.domain.MajorRole;
import com.donggree.graduation.internal.domain.RuleEvaluator;
import com.donggree.graduation.internal.domain.RuleResult;
import com.donggree.graduation.internal.domain.evaluation.CourseClassification;
import com.donggree.graduation.internal.domain.evaluation.EvaluationContext;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.transcript.TranscriptView;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

/**
 * 학업 리포트 조회(Query) 응용 서비스.
 * graduation은 저장 애그리거트가 없는 무상태 판정 모듈이므로 쓰기(Command) 서비스는 없다.
 * 이 서비스는 오케스트레이션만 담당한다 — 타 모듈 조회(transcript·curriculum), 평가 컨텍스트 구성,
 * 규칙 평가(RuleEvaluator) 위임. 결과 조립(집계·영역 분류)은 {@link GraduationReportAssembler}에 위임한다.
 */
@Service
public class GraduationQueryService {

    private final TranscriptLookupService transcriptLookupService;
    private final CurriculumLookupService curriculumLookupService;
    private final GraduationReportAssembler reportAssembler;
    private final EvaluationInputMapper inputMapper;
    private final Map<String, RuleEvaluator> evaluatorByTypeName;
    private final ApplicationEventPublisher eventPublisher;

    public GraduationQueryService(
            TranscriptLookupService transcriptLookupService,
            CurriculumLookupService curriculumLookupService,
            List<RuleEvaluator> evaluators,
            GraduationReportAssembler reportAssembler,
            EvaluationInputMapper inputMapper,
            ApplicationEventPublisher eventPublisher) {
        this.eventPublisher = eventPublisher;
        this.transcriptLookupService = transcriptLookupService;
        this.curriculumLookupService = curriculumLookupService;
        this.reportAssembler = reportAssembler;
        this.inputMapper = inputMapper;
        this.evaluatorByTypeName =
                evaluators.stream().collect(Collectors.toMap(RuleEvaluator::supportedTypeName, Function.identity()));
    }

    /** 요약 조회에 성공하면 조회 이벤트를 동기로 발행한다(포인트 최초 확인 적립). 리스너 실패는 응답에 영향을 주지 않는다. */
    public GraduationReportReadModel getReport(Long memberId) {
        GraduationReportReadModel report = assembleReport(evaluateTranscript(findTranscript(memberId)));
        eventPublisher.publishEvent(new GraduationReportViewedEvent(memberId));
        return report;
    }

    public AreaDetailReadModel getAreaDetail(Long memberId, CourseType courseType) {
        return assembleAreaDetail(courseType, evaluateTranscript(findTranscript(memberId)));
    }

    /** 임시 성적표도 사용자와 같은 판정·조립 경로를 사용하며, 저장 성적표는 조회하지 않는다. */
    public ReportPreviewReadModel preview(TranscriptView transcript) {
        ReportEvaluation evaluation = evaluateTranscript(transcript);
        GraduationReportReadModel report = assembleReport(evaluation);
        Map<CourseType, AreaDetailReadModel> details = new LinkedHashMap<>();
        for (var area : report.areaOverviews()) {
            CourseType courseType = CourseType.valueOf(area.courseType());
            details.put(courseType, assembleAreaDetail(courseType, evaluation));
        }
        return new ReportPreviewReadModel(report, details);
    }

    TranscriptView findTranscript(Long memberId) {
        return transcriptLookupService
                .findByMemberId(memberId)
                .orElseThrow(() -> new GeneralException(GraduationErrorCode.REPORT_NOT_FOUND));
    }

    /** 한 번의 미리보기에서는 세트 선택과 판정을 한 번만 수행해 요약·상세에 같은 결과를 사용한다. */
    private ReportEvaluation evaluateTranscript(TranscriptView transcript) {
        return evaluateTranscript(transcript, Map.of());
    }

    /** 계획한 과목은 성적표 원문이 없으므로 담은 요건으로 정한 분류를 함께 받아 같은 경로로 판정한다. */
    ReportEvaluation evaluateTranscript(
            TranscriptView transcript, Map<String, CourseClassificationView> plannedClassifications) {
        // 미식별 학과 성적표는 조회·관리만 허용하고 다른 학과의 세트로 대신 판정하지 않는다.
        if (transcript.departmentId() == null) {
            throw reportUnavailable(ReportUnavailableReason.DEPARTMENT_UNRESOLVED);
        }
        Map<String, CourseClassificationView> classifications = buildClassifications(transcript);
        classifications.putAll(plannedClassifications);
        ResolvedRules resolved = resolveScopedRules(transcript, classifications);
        List<ScopedRules> scopes = resolved.scopes();
        List<GraduationRuleView> rules =
                scopes.stream().flatMap(scope -> scope.rules().stream()).toList();
        return new ReportEvaluation(
                transcript,
                rules,
                // 사유·탭 상태도 규칙의 이수구분을 사용한다. 전공만 역할별 제1·제2전공으로 구분한다.
                rules,
                evaluateScopes(scopes),
                EvaluationContext.report(
                        EvaluationInputMapper.transcript(transcript),
                        EvaluationInputMapper.classifications(classifications)),
                requiresAccuracyWarning(transcript, resolved.dualMajor1Evaluated()),
                resolved.additionalNotices());
    }

    private GraduationReportReadModel assembleReport(ReportEvaluation evaluation) {
        return reportAssembler.assembleReport(
                evaluation.transcript(),
                evaluation.rules(),
                evaluation.statusRules(),
                evaluation.results(),
                evaluation.context(),
                evaluation.accuracyWarning(),
                evaluation.additionalNotices());
    }

    private boolean requiresAccuracyWarning(TranscriptView transcript, boolean dualMajor1Evaluated) {
        return (transcript.dualMajor1Id() != null && !dualMajor1Evaluated)
                || transcript.dualMajor2Id() != null
                || transcript.subMajor1Id() != null
                || transcript.subMajor2Id() != null
                || transcript.unresolvedAdditionalMajor()
                || transcript.transfer();
    }

    private AreaDetailReadModel assembleAreaDetail(CourseType courseType, ReportEvaluation evaluation) {
        TranscriptView transcript = evaluation.transcript();
        List<GraduationRuleView> allRules = evaluation.rules();
        List<GraduationRuleView> areaRules =
                allRules.stream().filter(r -> courseType.equals(r.courseType())).toList();
        List<GraduationRuleView> statusRules = evaluation.statusRules().stream()
                .filter(r -> courseType.equals(r.courseType()))
                .toList();
        Map<Long, RuleResult> resultByRuleId = evaluation.results();
        EvaluationContext context = evaluation.context();

        // REQUIRED_COURSE rule의 과목이 미이수된 경우에도 areaName을 알기 위해 별도 조회
        List<String> requiredCodes = reportAssembler.requiredCourseCodes(areaRules);
        Map<String, CourseClassificationView> supplementalCls = requiredCodes.isEmpty()
                ? Map.of()
                : curriculumLookupService.findCourseClassifications(requiredCodes, transcript.admissionYear());

        Map<String, CourseClassification> allCls =
                new HashMap<>(EvaluationInputMapper.classifications(supplementalCls));
        // 미이수 과목도 영역별 상세에 수강 기록으로 보이므로 같은 이수구분의 분류를 함께 채운다.
        context.getGradedCoursesByType(courseType).stream()
                .filter(cr -> cr.courseCode() != null)
                .forEach(cr -> {
                    CourseClassification cls = context.getClassification(cr);
                    if (cls != null) allCls.put(cr.courseCode(), cls);
                });

        // 필수 규칙은 다른 이수구분에 속하더라도 학수번호만 이수하면 충족이다.
        // 전체 규칙 중 학생에게 적용되는 REQUIRED_COURSE 코드 패턴을 모아, 학생 PDF 분류 탭에서
        // 해당 과목을 충족(SATISFIED)으로 표시하기 위한 기준으로 사용한다.
        List<String> roleRequiredCodes =
                reportAssembler.applicableRequiredCourseCodes(allRules, transcript.englishLevel(), courseType);

        return reportAssembler.assembleAreaDetail(
                courseType, areaRules, statusRules, resultByRuleId, context, allCls, roleRequiredCodes);
    }

    private Map<String, CourseClassificationView> buildClassifications(TranscriptView transcript) {
        List<String> courseCodes = transcript.courseRecords().stream()
                .map(CourseRecordView::courseCode)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        // course_classification에 등록된 과목: 명시적 분류 사용
        Map<String, CourseClassificationView> explicit =
                curriculumLookupService.findCourseClassifications(courseCodes, transcript.admissionYear());

        // 미등록 과목: PDF course_type_name → courseType/areaName 추론
        Map<String, CourseClassificationView> classificationByCourseCode = new HashMap<>(explicit);
        transcript.courseRecords().stream()
                .filter(cr -> cr.courseCode() != null)
                .forEach(cr -> {
                    CourseClassificationView chosen = inferClassification(cr.courseTypeName());
                    if (cr.courseTypeChosen() && chosen.courseType() != null) {
                        // 학과를 바꾼 학생이 고른 이수구분은 등록 분류보다 앞선다. 이수구분이 같으면 등록 분류의 영역을 살린다.
                        CourseClassificationView registered = explicit.get(cr.courseCode());
                        if (registered == null || registered.courseType() != chosen.courseType())
                            classificationByCourseCode.put(cr.courseCode(), chosen);
                    } else if (isTeachingCourseType(cr.courseTypeName())
                            || "대기".equals(cr.courseTypeName())
                            || "나노".equals(cr.courseTypeName())) {
                        // 교직·대학전공기초·나노디그리는 원문 이수구분에 합의된 표시 분류를 유지한다.
                        classificationByCourseCode.put(cr.courseCode(), inferClassification(cr.courseTypeName()));
                    } else if (!explicit.containsKey(cr.courseCode())) {
                        classificationByCourseCode.put(cr.courseCode(), inferClassification(cr.courseTypeName()));
                    }
                });

        return classificationByCourseCode;
    }

    // course_classification 미등록 과목의 courseType/areaName을 PDF 이수구분으로 추론한다.
    // 테스트에서 직접 검증하기 위해 package-private으로 노출한다.
    static CourseClassificationView inferClassification(String courseTypeName) {
        if (courseTypeName == null) return new CourseClassificationView(null, null, null, null);
        return switch (courseTypeName) {
            case "공교" -> new CourseClassificationView(CourseType.COMMON_GENERAL, null, null, null);
            case "학기" -> new CourseClassificationView(CourseType.ACADEMIC_FOUNDATION, null, null, null);
            case "전공", "전필", "전선" -> new CourseClassificationView(CourseType.FIRST_MAJOR, null, null, null);
            case "직선" -> new CourseClassificationView(CourseType.FIRST_MAJOR, "교직선택", null, null);
            case "직필" -> new CourseClassificationView(CourseType.FIRST_MAJOR, "교직필수", null, null);
            case "복수1", "복수2" -> new CourseClassificationView(CourseType.SECOND_MAJOR, null, null, null);
            case "대기" -> new CourseClassificationView(CourseType.LIBERAL_ARTS, "대학전공기초", null, null);
            case "나노" -> new CourseClassificationView(CourseType.LIBERAL_ARTS, "나노디그리", null, null);
            case "일교" -> new CourseClassificationView(CourseType.LIBERAL_ARTS, "일반교양", null, null);
            case "자선" -> new CourseClassificationView(CourseType.LIBERAL_ARTS, "자유선택", null, null);
            default -> new CourseClassificationView(null, null, null, null);
        };
    }

    private static boolean isTeachingCourseType(String courseTypeName) {
        return "직선".equals(courseTypeName) || "직필".equals(courseTypeName);
    }

    private Map<Long, RuleResult> evaluateRules(List<GraduationRuleView> rules, EvaluationContext context) {
        Map<Long, RuleResult> results = new LinkedHashMap<>();
        for (GraduationRuleView rule : rules) {
            RuleEvaluator evaluator = evaluatorByTypeName.get(rule.typeName());
            if (evaluator != null) {
                results.put(rule.id(), evaluator.evaluate(inputMapper.rule(rule), context));
            }
        }
        return results;
    }

    private ResolvedRules resolveScopedRules(
            TranscriptView transcript, Map<String, CourseClassificationView> classifications) {
        List<ScopedRules> scopes = new java.util.ArrayList<>();
        List<AdditionalNotice> notices = new java.util.ArrayList<>();
        MajorRole primaryRole = hasDualMajor(transcript) ? MajorRole.DUAL_PRIMARY : MajorRole.SINGLE_PRIMARY;

        RequirementSetView primarySet = findRequirementSet(
                transcript.departmentId(), transcript.admissionYear(), transcript.engineeringCertified());
        addNotice(notices, primarySet);
        List<GraduationRuleView> primaryRules = filterRules(primarySet.id(), primaryRole);
        scopes.add(new ScopedRules(
                primaryRules,
                EvaluationContext.primary(
                        EvaluationInputMapper.transcript(transcript),
                        EvaluationInputMapper.classifications(classifications),
                        primaryRole)));

        boolean dualMajor1Evaluated = addSecondaryScope(scopes, transcript, classifications, notices);
        return new ResolvedRules(scopes, dualMajor1Evaluated, List.copyOf(notices));
    }

    private boolean addSecondaryScope(
            List<ScopedRules> scopes,
            TranscriptView transcript,
            Map<String, CourseClassificationView> classifications,
            List<AdditionalNotice> notices) {
        if (transcript.dualMajor1Id() == null) return true;

        // 복수전공도 학생의 교육과정 적용년도에 해당하는 심화 또는 공통 세트를 사용한다.
        RequirementSetView secondarySet = curriculumLookupService
                .findActiveRequirementSet(transcript.dualMajor1Id(), transcript.admissionYear(), true)
                .orElse(null);
        if (secondarySet == null) return false;

        List<GraduationRuleView> secondaryRules = filterRules(secondarySet.id(), MajorRole.SECONDARY).stream()
                .map(this::asSecondaryMajorRule)
                .toList();
        if (secondaryRules.isEmpty()) return false;

        addNotice(notices, secondarySet);
        scopes.add(new ScopedRules(
                secondaryRules,
                EvaluationContext.secondary(
                        EvaluationInputMapper.transcript(transcript),
                        EvaluationInputMapper.classifications(classifications),
                        "복수1")));
        return true;
    }

    private void addNotice(List<AdditionalNotice> notices, RequirementSetView set) {
        if (set.studentNotice() == null || set.studentNotice().isBlank()) return;
        notices.add(new AdditionalNotice(
                set.id(),
                set.collegeName(),
                set.departmentName(),
                set.track(),
                set.yearStart(),
                set.yearEnd(),
                set.studentNotice()));
    }

    private RequirementSetView findRequirementSet(Long departmentId, int admissionYear, boolean engineeringCertified) {
        return curriculumLookupService
                .findActiveRequirementSet(departmentId, admissionYear, engineeringCertified)
                .orElseThrow(() -> reportUnavailable(ReportUnavailableReason.REQUIREMENT_SET_MISSING));
    }

    /** 기존 코드·상태(404 GRADUATION404_2)를 유지하고 화면 안내용 세부 사유만 result에 싣는다. */
    private static GeneralException reportUnavailable(ReportUnavailableReason reason) {
        return new GeneralException(GraduationErrorCode.REQUIREMENT_SET_NOT_FOUND, ReportUnavailableResult.of(reason));
    }

    private List<GraduationRuleView> filterRules(Long requirementSetId, MajorRole role) {
        return curriculumLookupService.findGraduationRules(requirementSetId).stream()
                .filter(rule -> inputMapper.applies(rule, role))
                .toList();
    }

    private GraduationRuleView asSecondaryMajorRule(GraduationRuleView rule) {
        CourseType displayType =
                rule.courseType() == CourseType.FIRST_MAJOR ? CourseType.SECOND_MAJOR : rule.courseType();
        // 주전공 규칙과 ID가 겹치지 않도록 리포트 조립에만 쓰이는 음수 스코프 ID를 부여한다.
        long scopedRuleId = -(1_000_000_000L + rule.id());
        // 학문기초·교양은 원래 탭, 이수구분 없는 일반 요건은 요약에 표시한다.
        // 역할 접두어 없이 규칙명을 유지해 같은 위치의 미충족 문구만 중복 제거한다.
        return new GraduationRuleView(scopedRuleId, rule.typeName(), displayType, rule.ruleName(), rule.ruleConfig());
    }

    private Map<Long, RuleResult> evaluateScopes(List<ScopedRules> scopes) {
        Map<Long, RuleResult> results = new LinkedHashMap<>();
        for (ScopedRules scope : scopes) {
            results.putAll(evaluateRules(scope.rules(), scope.context()));
        }
        return results;
    }

    private boolean hasDualMajor(TranscriptView transcript) {
        return transcript.dualMajorDeclared() || transcript.dualMajor1Id() != null || transcript.dualMajor2Id() != null;
    }

    record ReportEvaluation(
            TranscriptView transcript,
            List<GraduationRuleView> rules,
            List<GraduationRuleView> statusRules,
            Map<Long, RuleResult> results,
            EvaluationContext context,
            boolean accuracyWarning,
            List<AdditionalNotice> additionalNotices) {}

    private record ScopedRules(List<GraduationRuleView> rules, EvaluationContext context) {}

    private record ResolvedRules(
            List<ScopedRules> scopes, boolean dualMajor1Evaluated, List<AdditionalNotice> additionalNotices) {}
}
