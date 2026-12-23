package com.donggree.graduation.internal.application.query;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import com.donggree.curriculum.CourseClassificationView;
import com.donggree.curriculum.CourseType;
import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.curriculum.RequirementSetView;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.NewStudent;
import com.donggree.graduation.PlannedCourse;
import com.donggree.graduation.PlannedGraduationService.CourseCandidate;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.graduation.PlannedGraduationView.Check;
import com.donggree.graduation.PlannedGraduationView.CodeStatus;
import com.donggree.graduation.PlannedGraduationView.CourseResult;
import com.donggree.graduation.PlannedGraduationView.Group;
import com.donggree.graduation.PlannedGraduationView.Item;
import com.donggree.graduation.RequirementKey;
import com.donggree.graduation.internal.application.report.PlannedRequirementAssembler;
import com.donggree.graduation.internal.domain.evaluator.courses.PrerequisiteEvaluator;
import com.donggree.graduation.internal.domain.evaluator.courses.RequiredCourseEvaluator;
import com.donggree.graduation.internal.domain.evaluator.courses.ScienceConflictEvaluator;
import com.donggree.graduation.internal.domain.evaluator.credits.GpaEvaluator;
import com.donggree.graduation.internal.domain.evaluator.credits.MinCreditsEvaluator;
import com.donggree.graduation.internal.domain.evaluator.credits.TotalCreditsEvaluator;
import com.donggree.graduation.internal.domain.evaluator.qualification.EnglishCourseEvaluator;
import com.donggree.graduation.internal.domain.evaluator.qualification.ThesisEvaluator;
import com.donggree.graduation.internal.infrastructure.rule.JacksonReportSettingsReader;
import com.donggree.graduation.internal.infrastructure.rule.JacksonRuleConfigurationReader;
import com.donggree.graduation.support.EvaluationTestInputs;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.TranscriptLookupService;
import com.donggree.transcript.TranscriptView;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlannedGraduationQueryServiceTest {

    private static final Long MEMBER_ID = 1L;
    private static final String EAS1 = "required:COMMON_GENERAL:RGC1080";
    private static final String EAS2 = "required:COMMON_GENERAL:RGC1081";
    private static final String MAJOR = "free:FIRST_MAJOR";

    private final TranscriptLookupService transcripts = mock(TranscriptLookupService.class);
    private final CurriculumLookupService curriculum = mock(CurriculumLookupService.class);
    private final List<GraduationRuleView> rules = new ArrayList<>();
    private final Map<String, CourseClassificationView> classifications = new HashMap<>();
    private PlannedGraduationQueryService service;

    @BeforeEach
    void setUp() {
        var graduation = new GraduationQueryService(
                transcripts,
                curriculum,
                List.of(
                        new RequiredCourseEvaluator(),
                        new MinCreditsEvaluator(),
                        new EnglishCourseEvaluator(),
                        new ThesisEvaluator(),
                        new GpaEvaluator(),
                        new PrerequisiteEvaluator(),
                        new ScienceConflictEvaluator(),
                        new TotalCreditsEvaluator()),
                EvaluationTestInputs.assembler(),
                EvaluationTestInputs.mapper(),
                event -> {});
        service = new PlannedGraduationQueryService(
                graduation,
                curriculum,
                new PlannedRequirementAssembler(
                        new JacksonRuleConfigurationReader(),
                        new JacksonReportSettingsReader(),
                        EvaluationTestInputs.mapper()),
                EvaluationTestInputs.mapper());

        lenient()
                .when(curriculum.findActiveRequirementSet(100L, 2023, false))
                .thenReturn(Optional.of(new RequirementSetView(10L, 100L, 2020, 2025)));
        lenient().when(curriculum.findGraduationRules(10L)).thenReturn(rules);
        lenient()
                .when(curriculum.findCourseClassifications(anyList(), anyInt()))
                .thenAnswer(call -> {
                    Map<String, CourseClassificationView> found = new HashMap<>(classifications);
                    found.keySet().retainAll(call.<List<String>>getArgument(0));
                    return found;
                });

        rule("TOTAL_CREDITS", null, "총 취득학점이 130학점 이상이어야 합니다.", "{\"minCredits\":130}");
        rule("GPA", null, "총 평점평균이 2.0 이상이어야 합니다.", "{\"minGpa\":2.0}");
        rule(
                "MIN_CREDITS",
                CourseType.COMMON_GENERAL,
                "공통교양을 17학점 이상 이수해야 합니다.",
                "{\"courseType\":\"COMMON_GENERAL\",\"minCredits\":17}");
        rule(
                "MIN_CREDITS",
                CourseType.COMMON_GENERAL,
                "리더십을 2학점 이상 이수해야 합니다.",
                "{\"courseType\":\"COMMON_GENERAL\",\"areaNames\":[\"리더십\"],\"minCredits\":2}");
        rule("REQUIRED_COURSE", CourseType.COMMON_GENERAL, "EAS1은 필수 과목입니다.", "{\"courseCodes\":[\"RGC1080\"]}");
        rule("REQUIRED_COURSE", CourseType.COMMON_GENERAL, "EAS2는 필수 과목입니다.", "{\"courseCodes\":[\"RGC1081\"]}");
        rule(
                "PREREQUISITE",
                CourseType.COMMON_GENERAL,
                "EAS2 이전에 EAS1을 선이수해야 합니다.",
                "{\"targetCourseCodes\":[\"RGC1081\"],\"prerequisiteCourseCodes\":[\"RGC1080\"]}");
        rule(
                "MIN_CREDITS",
                CourseType.FIRST_MAJOR,
                "전공을 72학점 이상 이수해야 합니다.",
                "{\"courseType\":\"FIRST_MAJOR\",\"minCredits\":72}");
        classify("RGC1080", CourseType.COMMON_GENERAL, "영어", null, null);
        classify("RGC1081", CourseType.COMMON_GENERAL, "영어", null, null);
    }

    @Test
    void 미충족_규칙을_담을_수_있는_요건과_직접_확인할_요건으로_나눈다() {
        rule("THESIS", null, "졸업논문을 제출해야 합니다.", "{}");
        transcript(false);

        PlannedGraduationView view = evaluate();

        assertThat(view.earnedCredits()).isEqualTo(6);
        assertThat(view.targetCredits()).isEqualTo(130);
        assertThat(view.groups())
                .extracting(Group::name, Group::remainingCredits)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("공통교양", 17),
                        org.assertj.core.groups.Tuple.tuple("제1전공", 66),
                        org.assertj.core.groups.Tuple.tuple("일반교양", 0));
        List<Item> general = view.groups().getFirst().items();
        assertThat(general)
                .extracting(Item::key)
                .containsExactly(EAS1, EAS2, "area:COMMON_GENERAL:리더십", "free:COMMON_GENERAL");
        assertThat(general.get(0).name()).isEqualTo("EAS1");
        assertThat(general.get(0).areaNames()).containsExactly("영어");
        assertThat(general.get(1).prerequisiteKeys()).containsExactly(EAS1);
        assertThat(general.get(2).remainingCredits()).isEqualTo(2);
        assertThat(view.checks())
                .extracting(Check::name, Check::satisfied)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("졸업논문을 제출해야 합니다.", false),
                        org.assertj.core.groups.Tuple.tuple("외국어패스를 충족해야 합니다.", false));
    }

    @Test
    void 이미_충족한_요건은_직접_확인할_요건에_나오지_않는다() {
        transcript(true);

        assertThat(evaluate().checks()).isEmpty();
    }

    @Test
    void 여러_과목_조합에서_고르는_필수_규칙은_학수번호로_확인되면_충족된다() {
        rule(
                "REQUIRED_COURSE",
                CourseType.FIRST_MAJOR,
                "컴퓨터구성 또는 운영체제는 필수 과목입니다.",
                "{\"requiredCourseSets\":[[[\"CSE2001\"]],[[\"CSE2002\"]]]}");
        transcript(true);

        assertThat(evaluate().checks()).extracting(Check::satisfied).containsExactly(false);
        PlannedGraduationView planned = evaluate(course("a", "2027-1", MAJOR, "CSE2002", false));
        assertThat(planned.checks()).extracting(Check::satisfied).containsExactly(true);
        assertThat(status(planned, "a")).isEqualTo(CodeStatus.CONFIRMED);
    }

    @Test
    void 영어_강의로_표시한_과목만_영어강의로_센다() {
        rule(
                "ENGLISH_COURSE",
                null,
                "영어강의를 전공 2개 과목 이상 수강해야 합니다.",
                "{\"courseTypes\":[\"FIRST_MAJOR\"],\"minCount\":2}");
        transcript(true, true);

        assertThat(evaluate(
                                course("a", "2027-1", MAJOR, null, true),
                                course("b", "2027-1", MAJOR, null, false),
                                course("c", "2027-1", "free:LIBERAL_ARTS", null, true))
                        .checks())
                .extracting(Check::satisfied)
                .containsExactly(false);
        assertThat(evaluate(course("a", "2027-1", MAJOR, null, true), course("b", "2027-1", MAJOR, null, true))
                        .checks())
                .extracting(Check::satisfied)
                .containsExactly(true);
    }

    @Test
    void 선이수_과목이_없거나_같은_학기거나_뒤에_있으면_알린다() {
        transcript(true);
        String warning = "EAS2 이전에 EAS1을 선이수해야 합니다.";

        assertThat(warnings(evaluate(course("b", "2027-1", EAS2, null, false)), "b"))
                .containsExactly(warning);
        assertThat(warnings(planEas("2027-1", "2027-1"), "b")).containsExactly(warning);
        assertThat(warnings(planEas("2027-2", "2027-1"), "b")).containsExactly(warning);
        assertThat(warnings(planEas("2027-2", "2027-1"), "a")).isEmpty();
        assertThat(warnings(planEas("2027-1", "2027-2"), "b")).isEmpty();
    }

    @Test
    void 겨울_계절학기는_같은_해_2학기_뒤이고_다음_해_1학기_앞이다() {
        transcript(true);

        assertThat(warnings(planEas("2027-동", "2027-2"), "b")).hasSize(1);
        assertThat(warnings(planEas("2027-2", "2027-동"), "b")).isEmpty();
        assertThat(warnings(planEas("2027-동", "2028-1"), "b")).isEmpty();
        assertThat(warnings(planEas("2027-하", "2027-2"), "b")).isEmpty();
    }

    @Test
    void 이미_이수한_선이수_과목을_인정한다() {
        transcript(true, false, record("RGC1080", "공교", 2, true));

        PlannedGraduationView view = evaluate(course("b", "2027-1", EAS2, null, false));

        assertThat(warnings(view, "b")).isEmpty();
    }

    @Test
    void 실험과_같은_분야의_개론을_함께_담으면_두_과목에_알린다() {
        rule("SCIENCE_CONFLICT", CourseType.ACADEMIC_FOUNDATION, "실험과 개론을 함께 들을 수 없습니다.", "{}");
        classify("PRI4001", CourseType.ACADEMIC_FOUNDATION, "과학", "실험", "물리");
        classify("PRI4002", CourseType.ACADEMIC_FOUNDATION, "과학", "개론", "물리");
        classify("PRI4003", CourseType.ACADEMIC_FOUNDATION, "과학", "개론", "화학");
        transcript(true);
        String key = "free:ACADEMIC_FOUNDATION";

        PlannedGraduationView view = evaluate(
                course("a", "2027-1", key, "PRI4001", false),
                course("b", "2027-2", key, "PRI4002", false),
                course("c", "2027-2", key, "PRI4003", false));

        assertThat(warnings(view, "a")).hasSize(1);
        assertThat(warnings(view, "b")).hasSize(1);
        assertThat(warnings(view, "c")).isEmpty();
    }

    @Test
    void 학수번호_확인_결과를_구분한다() {
        classify("RGC0100", CourseType.COMMON_GENERAL, "글쓰기", null, null);
        transcript(true, false, record("CSE1001", "전공", 3, true), record("CSE1002", "전공", 3, false));

        PlannedGraduationView view = evaluate(
                course("none", "2027-1", MAJOR, null, false),
                course("unknown", "2027-1", MAJOR, "ZZZ9999", false),
                course("again", "2027-2", MAJOR, "ZZZ9999", false),
                course("done", "2027-1", MAJOR, "CSE1001", false),
                course("retake", "2027-1", MAJOR, "CSE1002", false),
                course("type", "2027-1", MAJOR, "RGC0100", false),
                course("area", "2027-1", "area:COMMON_GENERAL:리더십", "RGC0100", false),
                course("required", "2027-1", MAJOR, "RGC1080", false));

        assertThat(status(view, "none")).isEqualTo(CodeStatus.NONE);
        assertThat(status(view, "unknown")).isEqualTo(CodeStatus.UNREGISTERED);
        assertThat(status(view, "again")).isEqualTo(CodeStatus.DUPLICATED);
        assertThat(status(view, "done")).isEqualTo(CodeStatus.COMPLETED);
        assertThat(status(view, "retake")).isEqualTo(CodeStatus.UNREGISTERED);
        assertThat(result(view, "type").classifiedAs()).isEqualTo("공통교양");
        assertThat(status(view, "type")).isEqualTo(CodeStatus.OTHER_TYPE);
        assertThat(status(view, "area")).isEqualTo(CodeStatus.DUPLICATED);
        assertThat(status(view, "required")).isEqualTo(CodeStatus.REQUIRED_COURSE);

        PlannedGraduationView area = evaluate(course("area", "2027-1", "area:COMMON_GENERAL:리더십", "RGC0100", false));
        assertThat(result(area, "area").classifiedAs()).isEqualTo("글쓰기");
    }

    @Test
    void 성적표에_반영된_학기에_담은_과목은_학수번호가_없어도_다시_세지_않는다() {
        transcript(true, false, new CourseRecordView("2026-겨울", "CSE1001", "전공", null, "과목", 3, true, false));

        PlannedGraduationView view = evaluate(
                course("past", "2026-2", MAJOR, null, true),
                course("same", "2026-동", MAJOR, null, true),
                course("next", "2027-1", MAJOR, null, true));

        assertThat(status(view, "past")).isEqualTo(CodeStatus.SEMESTER_COMPLETED);
        assertThat(status(view, "same")).isEqualTo(CodeStatus.SEMESTER_COMPLETED);
        assertThat(status(view, "next")).isEqualTo(CodeStatus.NONE);
    }

    @Test
    void 같은_과목을_먼저_다른_요건에_담았어도_필수로_담은_쪽을_센다() {
        transcript(true);

        PlannedGraduationView view = evaluate(
                course("free", "2027-1", "free:COMMON_GENERAL", "RGC1080", false),
                course("required", "2027-2", EAS1, null, false));

        assertThat(status(view, "free")).isEqualTo(CodeStatus.DUPLICATED);
        assertThat(status(view, "required")).isEqualTo(CodeStatus.CONFIRMED);
        assertThat(view.courses()).extracting(CourseResult::id).containsExactly("free", "required");
    }

    @Test
    void 필수_규칙의_동일유사_학수번호는_같은_과목으로_본다() {
        rule(
                "REQUIRED_COURSE",
                CourseType.FIRST_MAJOR,
                "자료구조는 필수 과목입니다.",
                "{\"courseCodes\":[\"CSC2007\",\"CSE2017\"]}");
        String required = "required:FIRST_MAJOR:CSC2007";
        transcript(true);

        assertThat(status(evaluate(course("a", "2027-1", MAJOR, "CSE2017", false)), "a"))
                .isEqualTo(CodeStatus.REQUIRED_COURSE);
        assertThat(status(
                        evaluate(
                                course("a", "2027-1", MAJOR, "CSE2017", false),
                                course("b", "2027-2", required, null, false)),
                        "a"))
                .isEqualTo(CodeStatus.DUPLICATED);

        transcript(true, false, record("CSE2017", "전공", 3, true));
        assertThat(status(evaluate(course("b", "2027-1", required, null, false)), "b"))
                .isEqualTo(CodeStatus.COMPLETED);
    }

    @Test
    void 등록_분류에_영역이_없으면_영역_요건으로_확인하지_않는다() {
        classify("RGC0200", CourseType.COMMON_GENERAL, null, null, null);
        transcript(true);

        assertThat(status(evaluate(course("a", "2027-1", "area:COMMON_GENERAL:리더십", "RGC0200", false)), "a"))
                .isEqualTo(CodeStatus.UNREGISTERED);
    }

    @Test
    void 과목마다_담을_요건을_필수_영역_이수구분_순으로_찾고_이수한_과목은_뺀다() {
        rule(
                "REQUIRED_COURSE",
                CourseType.FIRST_MAJOR,
                "자료구조는 필수 과목입니다.",
                "{\"courseCodes\":[\"CSE2017\",\"CSC2007\"]}");
        classify("RGC1050", CourseType.COMMON_GENERAL, "리더십", null, null);
        classify("RGC1010", CourseType.COMMON_GENERAL, "명작", null, null);
        transcript(true, false, record("CSE1001", "전공", 3, true), record("CSE1002", "전공", 3, false));

        assertThat(service.findRequirementKeys(
                        MEMBER_ID,
                        List.of(
                                new CourseCandidate("CSC2007", "전공"),
                                new CourseCandidate("RGC1050", "공교"),
                                new CourseCandidate("RGC1010", "일교"),
                                new CourseCandidate("CSE4001", "전공"),
                                new CourseCandidate("LIB0001", "일교"),
                                new CourseCandidate("CSE1001", "전공"),
                                new CourseCandidate("CSE1002", "전공"),
                                new CourseCandidate("PRI4001", "학기"),
                                new CourseCandidate("ETC0001", "기타"))))
                .containsOnly(
                        Map.entry("CSC2007", "required:FIRST_MAJOR:CSE2017"),
                        Map.entry("RGC1050", "area:COMMON_GENERAL:리더십"),
                        Map.entry("RGC1010", "free:COMMON_GENERAL"),
                        Map.entry("CSE4001", MAJOR),
                        Map.entry("LIB0001", "free:LIBERAL_ARTS"),
                        Map.entry("CSE1002", MAJOR));
    }

    @Test
    void 성적표가_없으면_학업_리포트와_같은_404다() {
        given(transcripts.findByMemberId(MEMBER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(this::evaluate).isInstanceOf(GeneralException.class).hasMessageContaining("학업 리포트");
    }

    private PlannedGraduationView evaluate(PlannedCourse... courses) {
        return service.evaluate(MEMBER_ID, List.of(courses));
    }

    private PlannedGraduationView planEas(String first, String second) {
        return evaluate(course("a", first, EAS1, null, false), course("b", second, EAS2, null, false));
    }

    private static PlannedCourse course(String id, String semester, String key, String code, boolean english) {
        return new PlannedCourse(id, semester, RequirementKey.parse(key), code, 3, english);
    }

    @Test
    void 성적표가_없는_신입생은_고른_학과의_요건을_처음부터_모두_남긴다() {
        NewStudent student = new NewStudent(2023, 100L);

        PlannedGraduationView view = service.evaluate(student, List.of());

        assertThat(view.earnedCredits()).isZero();
        assertThat(view.targetCredits()).isEqualTo(130);
        assertThat(view.groups())
                .extracting(Group::name, Group::remainingCredits)
                .contains(tuple("공통교양", 17), tuple("제1전공", 72));
        assertThat(service.findRequirementKeys(student, List.of(new CourseCandidate("RGC1080", "공교"))))
                .containsEntry("RGC1080", EAS1);
    }

    @Test
    void 신입생은_심화과정_요건을_먼저_쓰고_없으면_일반과정_요건으로_판정한다() {
        given(curriculum.findActiveRequirementSet(200L, 2023, true))
                .willReturn(Optional.of(new RequirementSetView(10L, 200L, 2020, 2025)));
        given(curriculum.findActiveRequirementSet(200L, 2023, false))
                .willReturn(Optional.of(new RequirementSetView(99L, 200L, 2020, 2025)));
        given(curriculum.findActiveRequirementSet(400L, 2023, true)).willReturn(Optional.empty());
        given(curriculum.findActiveRequirementSet(400L, 2023, false))
                .willReturn(Optional.of(new RequirementSetView(10L, 400L, 2020, 2025)));

        // 일반과정 세트(99)에는 규칙이 없으므로 130학점이면 심화과정 세트를 쓴 것이다.
        assertThat(service.evaluate(new NewStudent(2023, 200L), List.of()).targetCredits())
                .isEqualTo(130);
        assertThat(service.evaluate(new NewStudent(2023, 400L), List.of()).targetCredits())
                .isEqualTo(130);
        assertThatThrownBy(() -> service.evaluate(new NewStudent(2023, 300L), List.of()))
                .isInstanceOf(GeneralException.class);
    }

    private static CourseResult result(PlannedGraduationView view, String id) {
        return view.courses().stream()
                .filter(course -> course.id().equals(id))
                .findFirst()
                .orElseThrow();
    }

    private static CodeStatus status(PlannedGraduationView view, String id) {
        return result(view, id).codeStatus();
    }

    private static List<String> warnings(PlannedGraduationView view, String id) {
        return result(view, id).warnings();
    }

    private void rule(String typeName, CourseType courseType, String name, String config) {
        rules.add(new GraduationRuleView((long) rules.size() + 1, typeName, courseType, name, config));
    }

    private void classify(String code, CourseType type, String area, String subCategory, String domain) {
        classifications.put(code, new CourseClassificationView(type, area, subCategory, domain));
    }

    private static CourseRecordView record(String code, String type, int credits, boolean passed) {
        return new CourseRecordView("2023-1", code, type, null, "과목", credits, passed, false);
    }

    private void transcript(boolean passed) {
        transcript(passed, false);
    }

    /** @param passed 외국어패스와 논문을 통과했는지 여부 */
    private void transcript(boolean passed, boolean englishTarget, CourseRecordView... extra) {
        List<CourseRecordView> records = new ArrayList<>(List.of(record("CSE0001", "전공", 6, true)));
        records.addAll(Arrays.asList(extra));
        TranscriptView view = new TranscriptView(
                1L,
                MEMBER_ID,
                100L,
                null,
                null,
                null,
                null,
                2023,
                "단일",
                false,
                6,
                BigDecimal.valueOf(4.0),
                "S1",
                englishTarget,
                null,
                passed,
                passed,
                false,
                false,
                false,
                false,
                records);
        given(transcripts.findByMemberId(MEMBER_ID)).willReturn(Optional.of(view));
    }
}
