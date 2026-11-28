package com.donggree.fence.internal.domain;

import static org.assertj.core.api.Assertions.*;

import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FencePlayerTest {
    final LocalDate day = LocalDate.of(2026, 11, 28);

    @Test
    void 하루에_여러_판을_풀어도_스트릭은_하루만_늘고_완료_수는_판마다_는다() {
        var player = new FencePlayer(1L);
        player.recordSolve(UUID.randomUUID(), day, 5, 40, true);
        player.recordSolve(UUID.randomUUID(), day, 7, 90, true);
        assertThat(player.streakOn(day)).isEqualTo(1);
        assertThat(player.getTotalSolved()).isEqualTo(2);
        player.recordSolve(UUID.randomUUID(), day.plusDays(1), 5, 50, true);
        assertThat(player.streakOn(day.plusDays(1))).isEqualTo(2);
        assertThat(player.solvedOn(day.plusDays(1))).isTrue();
    }

    @Test
    void 하루를_건너뛰면_스트릭은_0으로_보이고_다시_풀면_1부터_시작한다() {
        var player = new FencePlayer(1L);
        player.recordSolve(UUID.randomUUID(), day, 5, 40, true);
        assertThat(player.streakOn(day.plusDays(1))).isEqualTo(1);
        assertThat(player.streakOn(day.plusDays(2))).isZero();
        player.recordSolve(UUID.randomUUID(), day.plusDays(2), 5, 40, true);
        assertThat(player.streakOn(day.plusDays(2))).isEqualTo(1);
    }

    @Test
    void 최고_기록은_크기별로_힌트_없이_더_빨리_푼_판만_남긴다() {
        var player = new FencePlayer(1L);
        assertThat(player.recordSolve(UUID.randomUUID(), day, 7, 120, true)).isTrue();
        assertThat(player.recordSolve(UUID.randomUUID(), day, 7, 130, true)).isFalse();
        assertThat(player.recordSolve(UUID.randomUUID(), day, 7, 60, false)).isFalse();
        assertThat(player.recordSolve(UUID.randomUUID(), day, 7, 100, true)).isTrue();
        assertThat(player.bestSeconds(7)).isEqualTo(100);
        assertThat(player.bestSeconds(5)).isNull();
        assertThat(player.bestSeconds(10)).isNull();
    }

    @Test
    void 직전에_완성한_판은_다시_세지_않도록_알아본다() {
        var player = new FencePlayer(1L);
        var puzzle = UUID.randomUUID();
        player.recordSolve(puzzle, day, 5, 40, true);
        assertThat(player.alreadyCounted(puzzle)).isTrue();
        assertThat(player.alreadyCounted(UUID.randomUUID())).isFalse();
    }
}
