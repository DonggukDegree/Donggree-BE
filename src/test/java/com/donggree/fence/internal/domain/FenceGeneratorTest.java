package com.donggree.fence.internal.domain;

import static org.assertj.core.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FenceGeneratorTest {
    final FenceGenerator generator = new FenceGenerator();

    @ParameterizedTest
    @ValueSource(ints = {5, 7, 10})
    void 생성한_판은_논리만으로_정답_하나로_풀린다(int size) {
        var random = new SplittableRandom(size * 31L);
        for (int i = 0; i < 5; i++) {
            long started = System.nanoTime();
            var puzzle = generator.generate(size, random);
            long millis = (System.nanoTime() - started) / 1_000_000;
            var grid = new FenceGrid(size);
            var solver = new FenceSolver(grid, puzzle.clues());
            var solved = solver.solve().orElseThrow();
            boolean[] fences = new boolean[grid.edgeCount()];
            for (int e = 0; e < fences.length; e++) fences[e] = solved[e] == FenceSolver.FENCE;
            assertThat(puzzle.matches(fences)).isTrue();
            assertThat(solver.isSingleLoop(solved)).isTrue();
            int blanks = 0;
            for (int clue : puzzle.clues()) if (clue < 0) blanks++;
            assertThat(blanks).as("숫자를 일부 지운다").isPositive();
            System.out.printf("size=%d ms=%d blanks=%d/%d%n", size, millis, blanks, size * size);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 7, 10})
    void 정답이_아닌_울타리는_통과하지_않는다(int size) {
        var puzzle = generator.generate(size, new SplittableRandom(7));
        boolean[] fences = puzzle.solution();
        fences[0] = !fences[0];
        assertThat(puzzle.matches(fences)).isFalse();
    }
}
