package com.donggree.roadmap.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.roadmap.internal.domain.RoadmapPlan.Course;
import com.donggree.roadmap.internal.domain.RoadmapPlan.Semester;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class RoadmapPlanTest {

    @ParameterizedTest
    @CsvSource({"2027-1,24", "2027-2,24", "2027-하,8", "2027-동,8"})
    void 학기별_목표_학점은_상한까지만_정한다(String id, int max) {
        assertThatCode(() -> new Semester(id, max, 1, false)).doesNotThrowAnyException();
        assertInvalid(() -> new Semester(id, max + 1, 1, false));
        assertInvalid(() -> new Semester(id, -1, 1, false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027", "2027-3", "1999-1", "2027-1 ", "'"})
    void 없는_학기는_거부한다(String id) {
        assertInvalid(() -> new Semester(id, null, null, false));
    }

    @Test
    void 과목_학점과_글자_수와_학수번호_형식을_확인한다() {
        assertThat(course("a", "2027-1", 3, " 자료구조 ").name()).isEqualTo("자료구조");
        assertInvalid(() -> course("a", "2027-1", 0, "과목"));
        assertInvalid(() -> course("a", "2027-1", 5, "과목"));
        assertInvalid(() -> course("a", "2027-1", 3, "가".repeat(51)));
        assertInvalid(() -> course("<a>", "2027-1", 3, "과목"));
        assertInvalid(() -> new Course("a", "free:FIRST_MAJOR", "2027-1", "", "cse 1", "", 3, false));
    }

    @Test
    void 정규학기에_합계_24학점까지_담는다() {
        assertThatCode(() -> plan("2027-1", 4, 4, 4, 4, 4, 4)).doesNotThrowAnyException();
        assertInvalid(() -> plan("2027-1", 4, 4, 4, 4, 4, 4, 1));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-하", "2027-동"})
    void 계절학기에_합계_8학점까지_담는다(String id) {
        assertThatCode(() -> plan(id, 3, 3, 2)).doesNotThrowAnyException();
        assertInvalid(() -> plan(id, 3, 3, 3));
    }

    @Test
    void 중복된_학기나_과목과_계획에_없는_학기를_거부한다() {
        Semester semester = new Semester("2027-1", null, null, false);
        Course course = course("a", "2027-1", 3, "과목");
        assertInvalid(() -> new RoadmapPlan(List.of(semester, semester), List.of(), List.of()));
        assertInvalid(() -> new RoadmapPlan(List.of(semester), List.of(course, course), List.of()));
        assertInvalid(() -> new RoadmapPlan(List.of(), List.of(course), List.of()));
    }

    private static RoadmapPlan plan(String semester, int... credits) {
        return new RoadmapPlan(
                List.of(new Semester(semester, null, null, false)),
                IntStream.range(0, credits.length)
                        .mapToObj(i -> course("c" + i, semester, credits[i], "과목"))
                        .toList(),
                List.of());
    }

    private static Course course(String id, String semester, int credits, String name) {
        return new Course(id, "free:FIRST_MAJOR", semester, name, "", "", credits, false);
    }

    private static void assertInvalid(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
        assertThatThrownBy(call).isInstanceOf(IllegalArgumentException.class);
    }
}
