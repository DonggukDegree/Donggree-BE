package com.donggree.fence.internal.domain;

import java.util.Arrays;

/**
 * 출제된 판. 숫자(빈칸은 -1)와 정답 울타리.
 *
 * <p>정답은 서버 밖으로 그대로 나가지 않고 암호화된 판 토큰 안에만 담긴다.
 */
public record FencePuzzle(int size, int[] clues, boolean[] solution) {
    public FencePuzzle {
        var grid = new FenceGrid(size);
        if (clues.length != grid.cellCount() || solution.length != grid.edgeCount())
            throw new IllegalArgumentException("판 크기와 숫자·정답 길이가 맞지 않습니다.");
        for (int clue : clues) if (clue < -1 || clue > 3) throw new IllegalArgumentException("숫자는 0~3 또는 빈칸입니다.");
        clues = clues.clone();
        solution = solution.clone();
    }

    @Override
    public int[] clues() {
        return clues.clone();
    }

    @Override
    public boolean[] solution() {
        return solution.clone();
    }

    public boolean isFence(int edge) {
        return solution[edge];
    }

    /** 제출한 울타리 집합이 정답과 정확히 같은지. X 표시는 판정에 쓰지 않는다. */
    public boolean matches(boolean[] fences) {
        return Arrays.equals(solution, fences);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof FencePuzzle p
                && p.size == size
                && Arrays.equals(p.clues, clues)
                && Arrays.equals(p.solution, solution);
    }

    @Override
    public int hashCode() {
        return 31 * (31 * size + Arrays.hashCode(clues)) + Arrays.hashCode(solution);
    }

    @Override
    public String toString() {
        return "FencePuzzle[size=" + size + "]";
    }
}
