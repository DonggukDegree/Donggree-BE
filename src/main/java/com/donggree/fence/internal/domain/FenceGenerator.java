package com.donggree.fence.internal.domain;

import java.util.ArrayList;
import java.util.List;
import java.util.random.RandomGenerator;

/**
 * 무작위 판 생성기.
 *
 * <ol>
 *   <li>칸 하나에서 시작해 이웃 칸을 붙여 영역을 키운다. 영역 테두리가 정답 고리다. 바깥에 갇힌 구멍이 생기거나 두 칸이 꼭짓점으로만 맞닿으면
 *       고리가 둘로 나뉘거나 한 점에 4개 선이 모이므로 그런 칸은 붙이지 않는다.
 *   <li>모든 칸에 둘레 울타리 수를 적는다.
 *   <li>무작위 순서로 숫자를 지워 보고, 풀이기로 여전히 끝까지 풀리면 지운 채로 둔다.
 * </ol>
 */
public final class FenceGenerator {
    private static final int MAX_ATTEMPTS = 20;

    public FencePuzzle generate(int size, RandomGenerator random) {
        var grid = new FenceGrid(size);
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            boolean[] inside = growRegion(size, random);
            boolean[] solution = boundary(grid, inside);
            int[] clues = fullClues(grid, solution);
            var solved = new FenceSolver(grid, clues).solve();
            if (solved.isEmpty() || !sameFences(solved.get(), solution)) continue;
            removeClues(grid, clues, random);
            return new FencePuzzle(size, clues, solution);
        }
        throw new IllegalStateException("판 생성에 실패했습니다.");
    }

    private static void removeClues(FenceGrid grid, int[] clues, RandomGenerator random) {
        int[] order = shuffledCells(grid.cellCount(), random);
        for (int cell : order) {
            int kept = clues[cell];
            clues[cell] = -1;
            if (new FenceSolver(grid, clues).solve().isEmpty()) clues[cell] = kept;
        }
    }

    private static boolean[] growRegion(int size, RandomGenerator random) {
        int cells = size * size;
        boolean[] inside = new boolean[cells];
        int target = (int) Math.round(cells * (0.45 + random.nextDouble() * 0.15));
        inside[random.nextInt(cells)] = true;
        int count = 1;
        while (count < target) {
            List<Integer> frontier = new ArrayList<>();
            for (int cell = 0; cell < cells; cell++)
                if (!inside[cell] && touchesInside(size, inside, cell)) frontier.add(cell);
            boolean grown = false;
            while (!frontier.isEmpty()) {
                int cell = frontier.remove(random.nextInt(frontier.size()));
                inside[cell] = true;
                if (keepsSimpleLoop(size, inside, cell)) {
                    count++;
                    grown = true;
                    break;
                }
                inside[cell] = false;
            }
            if (!grown) break;
        }
        return inside;
    }

    private static boolean touchesInside(int size, boolean[] inside, int cell) {
        int r = cell / size;
        int c = cell % size;
        return at(size, inside, r - 1, c)
                || at(size, inside, r + 1, c)
                || at(size, inside, r, c - 1)
                || at(size, inside, r, c + 1);
    }

    /** 새 칸 주변 꼭짓점의 대각선 맞닿음과 바깥 영역의 구멍을 확인한다. */
    private static boolean keepsSimpleLoop(int size, boolean[] inside, int cell) {
        int r = cell / size;
        int c = cell % size;
        for (int vr = r; vr <= r + 1; vr++)
            for (int vc = c; vc <= c + 1; vc++) {
                boolean a = at(size, inside, vr - 1, vc - 1);
                boolean b = at(size, inside, vr - 1, vc);
                boolean d = at(size, inside, vr, vc - 1);
                boolean e = at(size, inside, vr, vc);
                if (a == e && b == d && a != b) return false;
            }
        return outsideReachesBorder(size, inside);
    }

    private static boolean outsideReachesBorder(int size, boolean[] inside) {
        int cells = size * size;
        boolean[] seen = new boolean[cells];
        int[] queue = new int[cells];
        int head = 0;
        int tail = 0;
        int outside = 0;
        for (int cell = 0; cell < cells; cell++) {
            if (inside[cell]) continue;
            outside++;
            int r = cell / size;
            int c = cell % size;
            if (r == 0 || c == 0 || r == size - 1 || c == size - 1) {
                seen[cell] = true;
                queue[tail++] = cell;
            }
        }
        while (head < tail) {
            int cell = queue[head++];
            int r = cell / size;
            int c = cell % size;
            int[][] around = {{r - 1, c}, {r + 1, c}, {r, c - 1}, {r, c + 1}};
            for (int[] next : around) {
                if (next[0] < 0 || next[1] < 0 || next[0] >= size || next[1] >= size) continue;
                int n = next[0] * size + next[1];
                if (inside[n] || seen[n]) continue;
                seen[n] = true;
                queue[tail++] = n;
            }
        }
        return tail == outside;
    }

    private static boolean at(int size, boolean[] inside, int r, int c) {
        return r >= 0 && c >= 0 && r < size && c < size && inside[r * size + c];
    }

    private static boolean[] boundary(FenceGrid grid, boolean[] inside) {
        boolean[] fences = new boolean[grid.edgeCount()];
        for (int e = 0; e < fences.length; e++) {
            int[] cells = grid.edgeCells(e);
            boolean a = inside[cells[0]];
            boolean b = cells.length > 1 && inside[cells[1]];
            fences[e] = a != b;
        }
        return fences;
    }

    private static int[] fullClues(FenceGrid grid, boolean[] solution) {
        int[] clues = new int[grid.cellCount()];
        for (int cell = 0; cell < clues.length; cell++)
            for (int e : grid.cellEdges(cell)) if (solution[e]) clues[cell]++;
        return clues;
    }

    private static boolean sameFences(byte[] state, boolean[] solution) {
        for (int e = 0; e < solution.length; e++) if ((state[e] == FenceSolver.FENCE) != solution[e]) return false;
        return true;
    }

    private static int[] shuffledCells(int count, RandomGenerator random) {
        int[] order = new int[count];
        for (int i = 0; i < count; i++) order[i] = i;
        for (int i = count - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            int t = order[i];
            order[i] = order[j];
            order[j] = t;
        }
        return order;
    }
}
