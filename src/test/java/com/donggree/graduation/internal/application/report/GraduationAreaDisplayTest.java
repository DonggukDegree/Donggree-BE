package com.donggree.graduation.internal.application.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import com.donggree.curriculum.CourseClassificationView;
import com.donggree.curriculum.CourseType;
import com.donggree.curriculum.GraduationRuleView;
import com.donggree.graduation.internal.application.evaluation.EvaluationInputMapper;
import com.donggree.graduation.internal.application.readmodel.AreaDetailReadModel;
import com.donggree.graduation.internal.domain.RuleResult;
import com.donggree.graduation.internal.domain.evaluator.credits.MinCreditsEvaluator;
import com.donggree.graduation.support.EvaluationTestInputs;
import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.TranscriptView;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GraduationAreaDisplayTest {
    private final GraduationReportAssembler assembler = EvaluationTestInputs.assembler();

    @ParameterizedTest
    @CsvSource({"FIRST_MAJOR,전공", "FIRST_MAJOR,전필", "SECOND_MAJOR,복수1", "SECOND_MAJOR,복수2"})
    void 두_전공의_영역_표시명을_통일하고_원문과_학점을_유지한다(CourseType type, String category) {
        var transcript = transcript(List.of(course("CSE0001", category, "기초"), course("CSE0002", category, "전문")));
        var classifications = Map.of(
                "CSE0001", new CourseClassificationView(type, null, null, null),
                "CSE0002", new CourseClassificationView(type, null, null, null));

        var detail = detail(type, transcript, classifications, List.of(), Map.of());

        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::areaName)
                .containsExactly("전공기초", "전공전문");
        assertThat(detail.creditStatus().earnedCredits()).isEqualTo(6);
        assertThat(transcript.courseRecords())
                .extracting(CourseRecordView::pdfAreaName)
                .containsExactly("기초", "전문");
        assertThat(classifications.values())
                .allSatisfy(cls -> assertThat(cls.areaName()).isNull());
    }

    @Test
    void 교직선택과_교직필수_과목을_제1전공_안의_별도_영역으로_표시한다() {
        var transcript = transcript(List.of(course("ERC0001", "직선", null), course("ERC0013", "직필", null)));
        var classifications = Map.of(
                "ERC0001", new CourseClassificationView(CourseType.FIRST_MAJOR, "교직선택", null, null),
                "ERC0013", new CourseClassificationView(CourseType.FIRST_MAJOR, "교직필수", null, null));
        var rules = List.of(
                new GraduationRuleView(
                        1L,
                        "MIN_CREDITS",
                        CourseType.FIRST_MAJOR,
                        "교직선택 3학점",
                        "{\"courseType\":\"FIRST_MAJOR\",\"areaNames\":[\"교직선택\"],\"minCredits\":3}"),
                new GraduationRuleView(
                        2L,
                        "MIN_CREDITS",
                        CourseType.FIRST_MAJOR,
                        "교직필수 3학점",
                        "{\"courseType\":\"FIRST_MAJOR\",\"areaNames\":[\"교직필수\"],\"minCredits\":3}"));

        var detail = detail(
                CourseType.FIRST_MAJOR,
                transcript,
                classifications,
                rules,
                Map.of(1L, new RuleResult("교직선택 3학점", true), 2L, new RuleResult("교직필수 3학점", true)));

        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::areaName)
                .containsExactly("교직선택", "교직필수");
        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::targetCredits)
                .containsExactly(3, 3);
        assertThat(detail.creditStatus().earnedCredits()).isEqualTo(6);
        assertThat(detail.creditStatus().targetCredits()).isEqualTo(6);
    }

    @Test
    void 분류정보의_축약명과_정식명을_같은_영역으로_묶고_목표와_필수_안내를_유지한다() {
        var transcript = transcript(List.of(course("CSE0001", "복수1", "기초"), course("CSE0002", "복수1", "기초")));
        var classifications = Map.of(
                "CSE0001", new CourseClassificationView(CourseType.FIRST_MAJOR, "기초", null, null),
                "CSE0002", new CourseClassificationView(CourseType.FIRST_MAJOR, "전공기초", null, null),
                "CSE0003", new CourseClassificationView(CourseType.FIRST_MAJOR, "기초", null, null));
        var minimum = new GraduationRuleView(
                1L, "MIN_CREDITS", CourseType.SECOND_MAJOR, "기초 9학점", "{\"areaNames\":[\"기초\"],\"minCredits\":9}");
        var required = new GraduationRuleView(
                2L, "REQUIRED_COURSE", CourseType.SECOND_MAJOR, "필수과목은 필수", "{\"courseCodes\":[\"CSE0003\"]}");

        var detail = detail(
                CourseType.SECOND_MAJOR,
                transcript,
                classifications,
                List.of(minimum, required),
                Map.of(1L, new RuleResult(minimum.ruleName(), false), 2L, new RuleResult(required.ruleName(), false)));

        assertThat(detail.areaDetails()).singleElement().satisfies(section -> {
            assertThat(section.areaName()).isEqualTo("전공기초");
            assertThat(section.earnedCredits()).isEqualTo(6);
            assertThat(section.targetCredits()).isEqualTo(9);
            assertThat(section.satisfied()).isFalse();
            assertThat(section.items()).hasSize(3).anySatisfy(item -> {
                assertThat(item.title()).isEqualTo("필수과목");
                assertThat(item.status()).isEqualTo("UNSATISFIED");
            });
        });
    }

    @ParameterizedTest
    @CsvSource({"COMMON_GENERAL,공교", "ACADEMIC_FOUNDATION,학기", "LIBERAL_ARTS,일교"})
    void 비전공_탭의_명시적_영역명은_바꾸지_않는다(CourseType type, String category) {
        var transcript = transcript(List.of(course("CSE0001", category, "기초")));
        var detail = detail(
                type,
                transcript,
                Map.of("CSE0001", new CourseClassificationView(type, "기초", null, null)),
                List.of(),
                Map.of());
        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::areaName)
                .containsExactly("기초");
    }

    @Test
    void 표시_변환_후에도_전문_원문_선택자의_복수전공_규칙_판정은_유지한다() {
        var transcript = transcript(List.of(course("CSE0001", "복수1", "전문")));
        var classifications = Map.of("CSE0001", new CourseClassificationView(CourseType.FIRST_MAJOR, null, null, null));
        var context = EvaluationTestInputs.secondary(transcript, classifications, "복수1");
        var rule = new GraduationRuleView(
                1L,
                "MIN_CREDITS",
                CourseType.FIRST_MAJOR,
                "전문 3학점",
                "{\"courseType\":\"FIRST_MAJOR\",\"pdfAreaNames\":[\"전문\"],\"minCredits\":3}");
        var before = new MinCreditsEvaluator().evaluate(EvaluationTestInputs.rule(rule), context);

        var detail = detail(CourseType.SECOND_MAJOR, transcript, classifications, List.of(), Map.of());

        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::areaName)
                .containsExactly("전공전문");
        assertThat(new MinCreditsEvaluator().evaluate(EvaluationTestInputs.rule(rule), context))
                .isEqualTo(before);
        assertThat(before.satisfied()).isTrue();
    }

    @Test
    void 단일_과목과_소분류_과목의_성적을_표시하고_탭_평점은_F를_포함해_계산한다() {
        var transcript = transcript(List.of(
                graded("GEN0001", 3, "A+", true),
                graded("GEN0002", 1, "B0", true),
                graded("GEN0003", 2, "C+", true),
                graded("GEN0004", 3, "F", false),
                graded("GEN0005", 1, "P", true),
                graded("OTH0001", 3, "D0", true)));
        var classifications = Map.of(
                "GEN0001", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0002", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", "실험", null),
                "GEN0003", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", "실험", null),
                "GEN0004", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0005", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "OTH0001", new CourseClassificationView(CourseType.LIBERAL_ARTS, "일반", null, null));

        var detail = detail(CourseType.COMMON_GENERAL, transcript, classifications, List.of(), Map.of());

        assertThat(detail.areaDetails()).singleElement().satisfies(section -> assertThat(section.items())
                .extracting(
                        AreaDetailReadModel.CourseItem::title,
                        AreaDetailReadModel.CourseItem::grade,
                        AreaDetailReadModel.CourseItem::detailGrades)
                .containsExactly(
                        tuple("실험", null, List.of("B0", "C+")),
                        tuple("GEN0001 과목", "A+", null),
                        tuple("GEN0005 과목", "P", null),
                        tuple("GEN0004 과목", "F", null)));
        // (A+ 4.5×3 + B0 3.0×1 + C+ 2.5×2 + F 0×3) / 9 = 2.39, P·다른 이수구분 제외
        assertThat(detail.gpa()).isEqualByComparingTo("2.39");
    }

    @Test
    void 미이수_과목은_수강_학점과_성적을_보이되_이수_학점과_충족_판정에서는_뺀다() {
        var transcript = transcript(List.of(
                graded("GEN0001", 3, "A0", true),
                graded("GEN0002", 2, "F", false),
                graded("GEN0003", 3, "F", false),
                new CourseRecordView("2023-1", "GEN0004", "공교", "소통", "GEN0004 과목", 1, false, false, "NP")));
        var classifications = Map.of(
                "GEN0001", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0002", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0003", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0004", new CourseClassificationView(CourseType.COMMON_GENERAL, "소통", null, null));
        var required = new GraduationRuleView(
                1L, "REQUIRED_COURSE", CourseType.COMMON_GENERAL, "GEN0003 과목은 필수", "{\"courseCodes\":[\"GEN0003\"]}");
        var context = EvaluationTestInputs.report(transcript, classifications);
        var allClassifications = new HashMap<>(EvaluationInputMapper.classifications(classifications));
        var detail = assembler.assembleAreaDetail(
                CourseType.COMMON_GENERAL,
                List.of(required),
                List.of(required),
                Map.of(1L, new RuleResult(required.ruleName(), false)),
                context,
                allClassifications,
                List.of("GEN0003"));

        assertThat(detail.areaDetails())
                .extracting(AreaDetailReadModel.AreaSection::areaName)
                .containsExactly("기초", "소통");
        var basic = detail.areaDetails().get(0);
        assertThat(basic.earnedCredits()).isEqualTo(3);
        assertThat(basic.satisfied()).isFalse();
        assertThat(basic.items())
                .extracting(
                        AreaDetailReadModel.CourseItem::title,
                        AreaDetailReadModel.CourseItem::credit,
                        AreaDetailReadModel.CourseItem::status,
                        AreaDetailReadModel.CourseItem::grade)
                // 필수 과목을 F로 들은 기록이 있으면 0학점 자리표시 대신 그 기록이 미충족으로 보인다.
                .containsExactly(
                        tuple("GEN0001 과목", 3, "OPTIONAL", "A0"),
                        tuple("GEN0002 과목", 2, "OPTIONAL", "F"),
                        tuple("GEN0003 과목", 3, "UNSATISFIED", "F"));
        // 미이수 과목만 있는 영역도 기록으로 보이고 이수 학점은 0이다.
        var communication = detail.areaDetails().get(1);
        assertThat(communication.earnedCredits()).isZero();
        assertThat(communication.items())
                .extracting(AreaDetailReadModel.CourseItem::credit, AreaDetailReadModel.CourseItem::grade)
                .containsExactly(tuple(1, "NP"));
        assertThat(detail.creditStatus().earnedCredits()).isEqualTo(3);
        assertThat(detail.unsatisfiedReasons()).containsExactly("GEN0003 과목은 필수");
    }

    @Test
    void 분류_없는_필수과목을_F로_들었으면_원문_영역에_수강_기록으로_묶는다() {
        var transcript = transcript(List.of(
                new CourseRecordView("2024-1", "PRI0006", "학기", "수학", "공학선형대수학", 3, false, false, "F"),
                new CourseRecordView("2023-1", "PRI0001", "학기", "수학", "미적분학", 3, true, false, "B0")));
        var classifications = Map.of(
                "PRI0006", new CourseClassificationView(CourseType.ACADEMIC_FOUNDATION, null, null, null),
                "PRI0001", new CourseClassificationView(CourseType.ACADEMIC_FOUNDATION, null, null, null));
        var required = new GraduationRuleView(
                1L,
                "REQUIRED_COURSE",
                CourseType.ACADEMIC_FOUNDATION,
                "공학선형대수학은 필수",
                "{\"courseCodes\":[\"PRI0006\"]}");

        var detail = detail(
                CourseType.ACADEMIC_FOUNDATION,
                transcript,
                classifications,
                List.of(required),
                Map.of(1L, new RuleResult(required.ruleName(), false)));

        assertThat(detail.areaDetails()).singleElement().satisfies(section -> {
            assertThat(section.areaName()).isEqualTo("수학");
            assertThat(section.earnedCredits()).isEqualTo(3);
            assertThat(section.satisfied()).isFalse();
            assertThat(section.items())
                    .extracting(AreaDetailReadModel.CourseItem::title, AreaDetailReadModel.CourseItem::status)
                    .containsExactly(tuple("미적분학", "OPTIONAL"), tuple("공학선형대수학", "UNSATISFIED"));
        });
    }

    @Test
    void 평가_가능한_성적이_없으면_탭_평점은_null이다() {
        var transcript = transcript(List.of(graded("GEN0001", 1, "P", true), course("GEN0002", "공교", "기초")));
        var classifications = Map.of(
                "GEN0001", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null),
                "GEN0002", new CourseClassificationView(CourseType.COMMON_GENERAL, "기초", null, null));

        var detail = detail(CourseType.COMMON_GENERAL, transcript, classifications, List.of(), Map.of());

        assertThat(detail.gpa()).isNull();
    }

    private AreaDetailReadModel detail(
            CourseType type,
            TranscriptView transcript,
            Map<String, CourseClassificationView> classifications,
            List<GraduationRuleView> rules,
            Map<Long, RuleResult> results) {
        var context = EvaluationTestInputs.report(transcript, classifications);
        var allClassifications = new HashMap<>(EvaluationInputMapper.classifications(classifications));
        // 실제 조회 서비스와 동일한 복수전공 수강별 분류 보충 경로 (미이수 수강 기록 포함)
        context.getGradedCoursesByType(type)
                .forEach(record -> allClassifications.put(record.courseCode(), context.getClassification(record)));
        // 실제 조회 서비스처럼 학생에게 적용되는 필수 학수번호를 충족·미충족 표시 기준으로 넘긴다.
        var requiredCodes = assembler.applicableRequiredCourseCodes(rules, transcript.englishLevel(), type);
        return assembler.assembleAreaDetail(type, rules, rules, results, context, allClassifications, requiredCodes);
    }

    private CourseRecordView course(String code, String category, String area) {
        return new CourseRecordView("2023-1", code, category, area, code + " 과목", 3, true, false);
    }

    private CourseRecordView graded(String code, int credits, String grade, boolean passed) {
        return new CourseRecordView("2023-1", code, "공교", "기초", code + " 과목", credits, passed, false, grade);
    }

    private TranscriptView transcript(List<CourseRecordView> records) {
        return new TranscriptView(
                1L,
                1L,
                100L,
                200L,
                null,
                null,
                null,
                2023,
                "학사과정",
                false,
                6,
                BigDecimal.valueOf(3.5),
                null,
                false,
                null,
                null,
                false,
                false,
                false,
                true,
                false,
                records);
    }
}
