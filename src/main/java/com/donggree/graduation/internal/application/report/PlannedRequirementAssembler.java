package com.donggree.graduation.internal.application.report;

import com.donggree.curriculum.CourseType;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.graduation.PlannedGraduationView.Check;
import com.donggree.graduation.PlannedGraduationView.Group;
import com.donggree.graduation.PlannedGraduationView.Item;
import com.donggree.graduation.RequirementKey;
import com.donggree.graduation.internal.application.evaluation.EvaluationInputMapper;
import com.donggree.graduation.internal.application.evaluation.RuleConfigurationReader;
import com.donggree.graduation.internal.domain.RuleResult;
import com.donggree.graduation.internal.domain.evaluation.CourseClassification;
import com.donggree.graduation.internal.domain.evaluation.EvaluationContext;
import com.donggree.graduation.internal.domain.rule.RuleConfiguration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * 성적표 판정의 미충족 규칙을 과목을 담을 수 있는 요건(필수 과목·영역 학점·이수구분 학점)과 직접 확인할 요건으로 나눈다.
 * 담을 수 있는 형태로 옮기지 못한 규칙은 빠뜨리지 않고 모두 직접 확인할 요건에 남긴다.
 */
@Component
public class PlannedRequirementAssembler {

    private static final List<CourseType> GROUP_ORDER = List.of(
            CourseType.COMMON_GENERAL,
            CourseType.ACADEMIC_FOUNDATION,
            CourseType.FIRST_MAJOR,
            CourseType.SECOND_MAJOR,
            CourseType.LIBERAL_ARTS);

    private final ReportRuleConfig config;
    private final ReportCreditTargets creditTargets;
    private final EvaluationInputMapper inputMapper;

    public PlannedRequirementAssembler(
            RuleConfigurationReader configurationReader,
            ReportSettingsReader displayReader,
            EvaluationInputMapper inputMapper) {
        this.config = new ReportRuleConfig(displayReader, configurationReader);
        this.creditTargets =
                new ReportCreditTargets(config, new AcademicFoundationCreditTargets(config, displayReader));
        this.inputMapper = inputMapper;
    }

    public record Requirements(List<Group> groups, List<GraduationRuleView> checkRules) {}

    /** @param requiredClassifications 필수 과목 학수번호의 등록 분류 */
    public Requirements assemble(
            List<GraduationRuleView> rules,
            Map<Long, RuleResult> results,
            EvaluationContext context,
            Map<String, CourseClassification> requiredClassifications) {
        List<GraduationRuleView> unsatisfied = rules.stream()
                .filter(rule -> results.containsKey(rule.id()))
                .filter(rule -> !GraduationAreaDetailAssembler.isRuleSatisfied(rule, results))
                .toList();
        Map<CourseType, Integer> remaining = new LinkedHashMap<>();
        for (CourseType type : GROUP_ORDER) {
            List<GraduationRuleView> typeRules =
                    rules.stream().filter(rule -> rule.courseType() == type).toList();
            // 이수구분이 없는 학생에게 빈 제2전공을 보이지 않는다. 일반교양은 요건이 없어도 담을 수 있다.
            if (typeRules.isEmpty() && type != CourseType.LIBERAL_ARTS) continue;
            remaining.put(
                    type,
                    creditTargets.buildTypeCredits(type, typeRules, context).remainingCredits());
        }

        Map<String, RequiredCourse> required = new LinkedHashMap<>();
        Map<String, Item> areas = new LinkedHashMap<>();
        List<GraduationRuleView> checkRules = new ArrayList<>();
        for (GraduationRuleView rule : unsatisfied) {
            if ("TOTAL_CREDITS".equals(rule.typeName())) continue;
            RequiredCourse course = requiredCourse(rule, remaining.keySet(), requiredClassifications);
            if (course != null) {
                required.putIfAbsent(course.key(), course);
                continue;
            }
            Item area = areaItem(rule, remaining.keySet(), context);
            if (area != null) {
                // 두 학과가 같은 영역을 요구하면 더 많이 남은 쪽만 보인다.
                areas.merge(area.key(), area, (a, b) -> a.remainingCredits() >= b.remainingCredits() ? a : b);
                continue;
            }
            if (isWholeTypeCredits(rule) && remaining.getOrDefault(rule.courseType(), 0) > 0) continue;
            checkRules.add(rule);
        }

        List<Group> groups = remaining.entrySet().stream()
                .map(entry -> new Group(
                        entry.getKey().name(),
                        ReportCreditTargets.courseTypeKoreanName(entry.getKey()),
                        entry.getValue(),
                        items(entry.getKey(), required, areas, rules, context)))
                .toList();
        return new Requirements(groups, List.copyOf(checkRules));
    }

    /** 같은 문구의 규칙은 한 번만 보인다. 모두 충족해야 충족으로 본다. */
    public List<Check> checks(List<GraduationRuleView> checkRules, Map<Long, RuleResult> plannedResults) {
        Map<String, Check> checks = new LinkedHashMap<>();
        for (GraduationRuleView rule : checkRules) {
            boolean satisfied = GraduationAreaDetailAssembler.isRuleSatisfied(rule, plannedResults);
            checks.merge(
                    rule.ruleName(),
                    new Check("rule:" + rule.id(), rule.ruleName(), satisfied),
                    (a, b) -> new Check(a.key(), a.name(), a.satisfied() && b.satisfied()));
        }
        return List.copyOf(checks.values());
    }

    public static String groupName(CourseType courseType) {
        return ReportCreditTargets.courseTypeKoreanName(courseType);
    }

    public List<String> requiredCodes(List<GraduationRuleView> rules) {
        return config.extractRequiredCodes(rules).stream()
                .filter(code -> !isPattern(code))
                .distinct()
                .toList();
    }

    /**
     * 동일유사 학수번호를 요건 키에 쓰는 대표 번호로 잇는다. 한 과목을 지정한 필수 규칙의 번호 목록에서만 만든다.
     * 여기에 없는 번호는 그 번호 자체가 대표다.
     */
    public Map<String, String> representativeCodes(List<GraduationRuleView> rules) {
        Map<String, String> result = new HashMap<>();
        for (GraduationRuleView rule : rules) {
            List<String> codes = requiredCourseCodes(rule);
            codes.forEach(code -> result.putIfAbsent(code, codes.getFirst()));
        }
        return Map.copyOf(result);
    }

    /** 규칙이 직접 가리키는 학수번호와 접두 패턴. 등록 분류가 없는 전공 과목도 규칙에 있으면 확인된 번호로 본다. */
    public List<String> mentionedCodes(List<GraduationRuleView> rules) {
        Set<String> codes = new HashSet<>();
        for (GraduationRuleView rule : rules) {
            switch (inputMapper.rule(rule).configuration()) {
                case RuleConfiguration.Prerequisite prerequisite -> {
                    addAll(codes, prerequisite.targetCourseCodes());
                    addAll(codes, prerequisite.prerequisiteCourseCodes());
                }
                case RuleConfiguration.MinCredits credits -> {
                    addAll(codes, credits.courseCodes());
                    if (credits.creditGroups() != null)
                        credits.creditGroups().forEach(group -> addAll(codes, group.courseCodes()));
                }
                case RuleConfiguration.RequiredCourse course -> {
                    addAll(codes, course.courseCodes());
                    addSets(codes, course.requiredCourseSets());
                }
                case RuleConfiguration.Thesis thesis -> addSets(codes, thesis.requiredCourseSets());
                default -> {}
            }
        }
        return List.copyOf(codes);
    }

    private List<Item> items(
            CourseType type,
            Map<String, RequiredCourse> required,
            Map<String, Item> areas,
            List<GraduationRuleView> rules,
            EvaluationContext context) {
        List<Item> items = new ArrayList<>();
        for (RequiredCourse course : required.values()) {
            if (course.type() != type) continue;
            items.add(new Item(
                    course.key(),
                    RequirementKey.Kind.REQUIRED,
                    course.name(),
                    0,
                    course.areaName() == null ? List.of() : List.of(course.areaName()),
                    prerequisiteKeys(course, required.values(), rules, context)));
        }
        areas.values().stream()
                .filter(item -> RequirementKey.parse(item.key()).courseType() == type)
                .forEach(items::add);
        boolean major = type == CourseType.FIRST_MAJOR || type == CourseType.SECOND_MAJOR;
        items.add(new Item(
                RequirementKey.free(type).value(),
                RequirementKey.Kind.FREE,
                major ? "전공 선택" : "과목 추가",
                0,
                List.of(),
                List.of()));
        return items;
    }

    private List<String> prerequisiteKeys(
            RequiredCourse course,
            Iterable<RequiredCourse> candidates,
            List<GraduationRuleView> rules,
            EvaluationContext context) {
        Set<String> keys = new LinkedHashSet<>();
        for (GraduationRuleView rule : rules) {
            if (!(inputMapper.rule(rule).configuration() instanceof RuleConfiguration.Prerequisite prerequisite))
                continue;
            if (!appliesTo(prerequisite, context)) continue;
            if (!context.codeMatchesAny(course.code(), prerequisite.targetCourseCodes())) continue;
            for (RequiredCourse candidate : candidates) {
                if (!candidate.key().equals(course.key())
                        && context.codeMatchesAny(candidate.code(), prerequisite.prerequisiteCourseCodes()))
                    keys.add(candidate.key());
            }
        }
        return List.copyOf(keys);
    }

    private static boolean appliesTo(RuleConfiguration.Prerequisite prerequisite, EvaluationContext context) {
        return !"englishLevel".equals(prerequisite.conditionField())
                || Objects.equals(
                        prerequisite.conditionValue(), context.getTranscript().englishLevel());
    }

    /** 한 과목(동일유사 과목 포함)을 지정한 규칙만 담을 수 있다. 과목 조합 중 고르는 규칙은 직접 확인한다. */
    private RequiredCourse requiredCourse(
            GraduationRuleView rule, Set<CourseType> types, Map<String, CourseClassification> classifications) {
        if (!types.contains(rule.courseType())) return null;
        List<String> codes = requiredCourseCodes(rule);
        if (codes.isEmpty()) return null;
        String areaName = codes.stream()
                .map(classifications::get)
                .filter(Objects::nonNull)
                .filter(classification -> classification.courseType() == rule.courseType())
                .map(CourseClassification::areaName)
                .filter(Objects::nonNull)
                .findFirst()
                .orElse(null);
        return new RequiredCourse(
                RequirementKey.required(rule.courseType(), codes.getFirst()).value(),
                rule.courseType(),
                codes.getFirst(),
                GraduationAreaDetailAssembler.extractCourseTitle(rule.ruleName()),
                areaName);
    }

    private List<String> requiredCourseCodes(GraduationRuleView rule) {
        if (!(inputMapper.rule(rule).configuration() instanceof RuleConfiguration.RequiredCourse settings)
                || settings.requiredCourseSets() != null
                || settings.courseCodes() == null) return List.of();
        return settings.courseCodes().stream()
                .filter(code -> code != null && !isPattern(code))
                .toList();
    }

    private Item areaItem(GraduationRuleView rule, Set<CourseType> types, EvaluationContext context) {
        RuleConfiguration.MinCredits settings = plainCredits(rule);
        if (settings == null || !types.contains(rule.courseType()) || isEmpty(settings.areaNames())) return null;
        List<String> areaNames =
                settings.areaNames().stream().distinct().sorted().toList();
        int remaining = config.adjustedTarget(rule, context, settings.minCredits())
                - context.getTotalPassedCreditsByTypeAndAreaNames(rule.courseType(), areaNames);
        if (remaining <= 0) return null;
        return new Item(
                RequirementKey.area(rule.courseType(), areaNames).value(),
                RequirementKey.Kind.AREA,
                String.join(", ", areaNames) + " 영역",
                remaining,
                areaNames,
                List.of());
    }

    private boolean isWholeTypeCredits(GraduationRuleView rule) {
        RuleConfiguration.MinCredits settings = plainCredits(rule);
        return settings != null && isEmpty(settings.areaNames());
    }

    /** 이수구분과 영역만으로 학점을 세는 규칙. 소분류·PDF 원문·학수번호 조건이 있으면 과목을 특정하지 않고는 채울 수 없다. */
    private RuleConfiguration.MinCredits plainCredits(GraduationRuleView rule) {
        if (rule.courseType() == null
                || !(inputMapper.rule(rule).configuration() instanceof RuleConfiguration.MinCredits settings))
            return null;
        String type = rule.courseType() == CourseType.SECOND_MAJOR
                ? CourseType.FIRST_MAJOR.name()
                : rule.courseType().name();
        boolean sameType =
                type.equals(settings.courseType()) || rule.courseType().name().equals(settings.courseType());
        boolean plain = sameType
                && settings.minCredits() != null
                && settings.minCount() == null
                && settings.creditSource() == null
                && settings.creditGroups() == null
                && isEmpty(settings.subCategories())
                && isEmpty(settings.pdfAreaNames())
                && isEmpty(settings.pdfCourseTypeNames())
                && isEmpty(settings.courseCodes());
        return plain ? settings : null;
    }

    private static boolean isPattern(String code) {
        return code.endsWith("*");
    }

    private static boolean isEmpty(List<String> values) {
        return values == null || values.isEmpty();
    }

    private static void addAll(Set<String> target, List<String> codes) {
        if (codes != null) target.addAll(codes);
    }

    private static void addSets(Set<String> target, List<List<List<String>>> sets) {
        if (sets != null) sets.forEach(set -> set.forEach(codes -> addAll(target, codes)));
    }

    private record RequiredCourse(String key, CourseType type, String code, String name, String areaName) {}
}
