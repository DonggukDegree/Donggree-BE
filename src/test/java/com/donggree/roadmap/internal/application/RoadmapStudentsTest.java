package com.donggree.roadmap.internal.application;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoadmapStudentsTest {

    @Test
    void 올해_입학했거나_내년에_입학할_학번만_신입생이다() {
        assertThat(RoadmapStudents.isFreshman(2027, 2027)).isTrue();
        assertThat(RoadmapStudents.isFreshman(2028, 2027)).isTrue();
        assertThat(RoadmapStudents.isFreshman(2026, 2027)).isFalse();
        assertThat(RoadmapStudents.isFreshman(2029, 2027)).isFalse();
        assertThat(RoadmapStudents.isFreshman(2027, 2028)).isFalse();
    }

    @Test
    void 처음_여는_해에는_2027학번부터_쓴다() {
        assertThat(RoadmapStudents.isFreshman(2027, 2026)).isTrue();
        assertThat(RoadmapStudents.isFreshman(2026, 2026)).isFalse();
    }
}
