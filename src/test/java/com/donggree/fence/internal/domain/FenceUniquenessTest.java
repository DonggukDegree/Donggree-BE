package com.donggree.fence.internal.domain;

import static org.assertj.core.api.Assertions.*;

import java.util.SplittableRandom;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** 풀이기와 무관한 완전 탐색으로 생성한 판의 해답이 정확히 하나인지 교차 검증한다. */
class FenceUniquenessTest {

    @ParameterizedTest
    @CsvSource({"5,30", "7,10"})
    void 생성한_판은_완전_탐색에서도_해답이_하나다(int size, int puzzles) {
        var generator = new FenceGenerator();
        var random = new SplittableRandom(2026 + size);
        for (int i = 0; i < puzzles; i++) {
            var puzzle = generator.generate(size, random);
            assertThat(new BruteForce(new FenceGrid(size), puzzle.clues()).count(2))
                    .isEqualTo(1);
        }
    }

    @Test
    void 숫자가_모자란_판은_해답이_여럿이라_풀이기가_풀지_않는다() {
        var grid = new FenceGrid(5);
        int[] clues = new int[25];
        java.util.Arrays.fill(clues, -1);
        clues[12] = 2;
        assertThat(new BruteForce(grid, clues).count(2)).isEqualTo(2);
        assertThat(new FenceSolver(grid, clues).solve()).isEmpty();
    }

    /** 변 순서대로 울타리/X를 정하며 점·숫자 조건으로 가지를 치고, 끝에서 단일 고리를 확인한다. */
    static final class BruteForce {
        final FenceGrid grid;
        final int[] clues;
        final byte[] state;
        final FenceSolver checker;
        final int[] order;
        int found;
        int limit;

        BruteForce(FenceGrid grid, int[] clues) {
            this.grid = grid;
            this.clues = clues;
            this.state = new byte[grid.edgeCount()];
            this.checker = new FenceSolver(grid, clues);
            // 행마다 위 가로변과 그 행의 세로변을 번갈아 정해야 점·숫자 조건이 일찍 걸러진다.
            int n = grid.size();
            this.order = new int[grid.edgeCount()];
            int i = 0;
            for (int r = 0; r <= n; r++) {
                for (int c = 0; c < n; c++) order[i++] = grid.h(r, c);
                if (r < n) for (int c = 0; c <= n; c++) order[i++] = grid.v(r, c);
            }
        }

        int count(int limit) {
            this.limit = limit;
            search(0);
            return found;
        }

        private void search(int index) {
            if (found >= limit) return;
            if (index == state.length) {
                if (checker.isSingleLoop(state)) found++;
                return;
            }
            int edge = order[index];
            for (byte value : new byte[] {FenceSolver.FENCE, FenceSolver.CROSS}) {
                state[edge] = value;
                if (!consistent(edge)) continue;
                if (value == FenceSolver.FENCE && closesLoop(edge)) {
                    // 고리가 닫히면 나머지는 모두 X여야 하므로 더 내려가지 않고 바로 판정한다.
                    byte[] rest = state.clone();
                    for (int e = 0; e < rest.length; e++)
                        if (rest[e] == FenceSolver.UNKNOWN) rest[e] = FenceSolver.CROSS;
                    if (checker.isSingleLoop(rest)) found++;
                    continue;
                }
                search(index + 1);
            }
            state[edge] = FenceSolver.UNKNOWN;
        }

        private boolean closesLoop(int edge) {
            int[] parent = new int[grid.vertexCount()];
            for (int v = 0; v < parent.length; v++) parent[v] = v;
            for (int e = 0; e < state.length; e++) {
                if (e == edge || state[e] != FenceSolver.FENCE) continue;
                int[] ends = grid.edgeVertices(e);
                parent[root(parent, ends[0])] = root(parent, ends[1]);
            }
            int[] ends = grid.edgeVertices(edge);
            return root(parent, ends[0]) == root(parent, ends[1]);
        }

        private static int root(int[] parent, int v) {
            while (parent[v] != v) v = parent[v] = parent[parent[v]];
            return v;
        }

        private boolean consistent(int edge) {
            for (int v : grid.edgeVertices(edge)) {
                int on = 0;
                int unknown = 0;
                for (int e : grid.vertexEdges(v)) {
                    if (state[e] == FenceSolver.FENCE) on++;
                    else if (state[e] == FenceSolver.UNKNOWN) unknown++;
                }
                if (on > 2 || (unknown == 0 && on == 1)) return false;
            }
            for (int c : grid.edgeCells(edge)) {
                if (clues[c] < 0) continue;
                int on = 0;
                int unknown = 0;
                for (int e : grid.cellEdges(c)) {
                    if (state[e] == FenceSolver.FENCE) on++;
                    else if (state[e] == FenceSolver.UNKNOWN) unknown++;
                }
                if (on > clues[c] || on + unknown < clues[c]) return false;
            }
            return true;
        }
    }
}
