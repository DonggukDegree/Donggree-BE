package com.donggree.graduation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.curriculum.CourseType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class RequirementKeyTest {

    @Test
    void 만든_키를_다시_읽으면_같은_요건이다() {
        for (RequirementKey key : List.of(
                RequirementKey.required(CourseType.FIRST_MAJOR, "CSE4066"),
                RequirementKey.area(CourseType.ACADEMIC_FOUNDATION, List.of("과학", "수학")),
                RequirementKey.free(CourseType.LIBERAL_ARTS))) {
            assertThat(RequirementKey.parse(key.value())).isEqualTo(key);
        }
        assertThat(RequirementKey.parse("area:ACADEMIC_FOUNDATION:과학|수학").areaNames())
                .containsExactly("과학", "수학");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "",
                "free",
                "free:",
                "free:NONE",
                "free:FIRST_MAJOR:CSE4066",
                "required:FIRST_MAJOR",
                "area:FIRST_MAJOR: ",
                "other:FIRST_MAJOR"
            })
    void 형식이_다르면_거부한다(String value) {
        assertThatThrownBy(() -> RequirementKey.parse(value)).isInstanceOf(IllegalArgumentException.class);
    }
}
