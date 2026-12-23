package com.donggree.place.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GrowthStageTest {

    @ParameterizedTest
    @CsvSource({"0, 1", "1, 1", "2, 2", "3, 2", "4, 3", "5, 3", "6, 4", "12, 4"})
    void 이수_학기_두_학기마다_한_단계씩_자란다(int semesters, int stage) {
        assertThat(GrowthStage.of(false, semesters)).isEqualTo(stage);
    }

    @Test
    void 성적표가_없으면_첫_단계이고_교직원은_마지막_단계다() {
        assertThat(GrowthStage.of(false, null)).isEqualTo(1);
        assertThat(GrowthStage.of(true, null)).isEqualTo(4);
    }
}
