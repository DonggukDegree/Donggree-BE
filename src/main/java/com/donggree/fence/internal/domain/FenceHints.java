package com.donggree.fence.internal.domain;

/**
 * 힌트 고르기. 틀린 표시가 있으면 그것부터 알려주고, 없으면 지금 상태에서 논리로 확정되는 변 하나를 알려준다.
 *
 * <p>틀린 표시는 정답과 다른 울타리이거나 정답 울타리 위의 X다. 맞는 표시만 남긴 상태에서 찾은 확정 변은 해답이 하나뿐이라 항상 정답과 같다.
 */
public final class FenceHints {
    public enum Kind {
        WRONG,
        FENCE,
        CROSS
    }

    public record Hint(int edge, Kind kind) {}

    private FenceHints() {}

    /** @param state 변마다 '0' 미정, '1' 울타리, '2' X */
    public static Hint next(FencePuzzle puzzle, byte[] state) {
        for (int e = 0; e < state.length; e++) {
            boolean fence = puzzle.isFence(e);
            if ((state[e] == FenceSolver.FENCE && !fence) || (state[e] == FenceSolver.CROSS && fence))
                return new Hint(e, Kind.WRONG);
        }
        var grid = new FenceGrid(puzzle.size());
        var deduction = new FenceSolver(grid, puzzle.clues()).nextDeduction(state);
        if (deduction.isPresent()) {
            int edge = deduction.get()[0];
            return new Hint(edge, puzzle.isFence(edge) ? Kind.FENCE : Kind.CROSS);
        }
        // 논리로 더 확정할 변이 없으면(모두 채운 경우 등) 아직 비어 있는 정답 울타리를 알려준다.
        for (int e = 0; e < state.length; e++)
            if (state[e] == FenceSolver.UNKNOWN) return new Hint(e, puzzle.isFence(e) ? Kind.FENCE : Kind.CROSS);
        return null;
    }
}
