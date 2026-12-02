package com.donggree.fence.internal.domain;

import static org.assertj.core.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FenceHintsTest {
    final FenceGenerator generator = new FenceGenerator();

    @ParameterizedTest
    @ValueSource(ints = {5, 7, 10})
    void 힌트만_따라가도_정답과_같은_판이_완성된다(int size) {
        var puzzle = generator.generate(size, new SplittableRandom(size));
        byte[] state = new byte[new FenceGrid(size).edgeCount()];
        for (int step = 0; step < state.length; step++) {
            var hint = FenceHints.next(puzzle, state);
            if (hint == null) break;
            assertThat(hint.kind()).isNotEqualTo(FenceHints.Kind.WRONG);
            assertThat(state[hint.edge()]).isEqualTo(FenceSolver.UNKNOWN);
            assertThat(hint.kind() == FenceHints.Kind.FENCE).isEqualTo(puzzle.isFence(hint.edge()));
            state[hint.edge()] = hint.kind() == FenceHints.Kind.FENCE ? FenceSolver.FENCE : FenceSolver.CROSS;
        }
        boolean[] fences = new boolean[state.length];
        for (int e = 0; e < state.length; e++) fences[e] = state[e] == FenceSolver.FENCE;
        assertThat(puzzle.matches(fences)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {5, 7, 10})
    void 틀린_울타리나_정답_위의_X가_있으면_그것부터_알려준다(int size) {
        var puzzle = generator.generate(size, new SplittableRandom(size + 1));
        byte[] state = new byte[new FenceGrid(size).edgeCount()];
        int wrongFence = -1;
        int wrongCross = -1;
        for (int e = 0; e < state.length && (wrongFence < 0 || wrongCross < 0); e++) {
            if (!puzzle.isFence(e) && wrongFence < 0) wrongFence = e;
            if (puzzle.isFence(e) && wrongCross < 0) wrongCross = e;
        }
        state[wrongCross] = FenceSolver.CROSS;
        assertThat(FenceHints.next(puzzle, state)).isEqualTo(new FenceHints.Hint(wrongCross, FenceHints.Kind.WRONG));
        state[wrongCross] = FenceSolver.UNKNOWN;
        state[wrongFence] = FenceSolver.FENCE;
        assertThat(FenceHints.next(puzzle, state)).isEqualTo(new FenceHints.Hint(wrongFence, FenceHints.Kind.WRONG));
    }
}
