package com.donggree.fence.internal.domain;

import static org.assertj.core.api.Assertions.*;

import org.junit.jupiter.api.Test;

class FenceRankingTest {
    @Test
    void 나보다_빠른_사람_수로_순위를_매겨_상위_퍼센트를_올림한다() {
        assertThat(FenceRanking.topPercent(0, 10)).isEqualTo(10);
        assertThat(FenceRanking.topPercent(1, 10)).isEqualTo(20);
        assertThat(FenceRanking.topPercent(9, 10)).isEqualTo(100);
        assertThat(FenceRanking.topPercent(0, 1000)).isEqualTo(1);
        assertThat(FenceRanking.topPercent(2, 7)).isEqualTo(43);
    }

    @Test
    void 기록_보유자가_5명_미만이거나_잘못된_값이면_계산하지_않는다() {
        assertThat(FenceRanking.topPercent(0, 4)).isNull();
        assertThat(FenceRanking.topPercent(5, 5)).isNull();
        assertThat(FenceRanking.topPercent(-1, 10)).isNull();
    }
}
