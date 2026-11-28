package com.donggree.fence.internal.domain;

import java.util.Optional;

/**
 * 사람이 쓰는 논리로 판을 푸는 풀이기. 추측·되돌리기 없이 확정되는 변만 채운다.
 *
 * <ul>
 *   <li>칸 규칙: 숫자만큼 울타리가 차면 나머지는 X, 남은 변을 다 써야 숫자가 차면 모두 울타리
 *   <li>점 규칙: 한 점의 울타리는 0개 또는 2개
 *   <li>고리 규칙: 다른 울타리를 남기거나 숫자가 덜 찬 채로 고리를 닫는 변은 X
 *   <li>한 수 앞보기: 어떤 변을 정했을 때 위 규칙만으로 모순이 나면 반대로 확정
 * </ul>
 *
 * <p>이 풀이기로 끝까지 풀리는 판만 출제하므로 해답은 하나뿐이고, 사용자는 찍지 않고도 풀 수 있다.
 */
public final class FenceSolver {
    public static final byte UNKNOWN = 0;
    public static final byte FENCE = 1;
    public static final byte CROSS = 2;

    private final FenceGrid grid;
    private final int[] clues;

    public FenceSolver(FenceGrid grid, int[] clues) {
        this.grid = grid;
        this.clues = clues;
    }

    /** 빈 판에서 끝까지 풀리면 확정된 상태를, 막히거나 모순이면 빈 값을 돌려준다. */
    public Optional<byte[]> solve() {
        byte[] state = new byte[grid.edgeCount()];
        if (!new Pass(state).run(-1)) return Optional.empty();
        while (!complete(state)) {
            if (!lookaheadStep(state)) return Optional.empty();
        }
        return isSingleLoop(state) ? Optional.of(state) : Optional.empty();
    }

    /**
     * 정답과 어긋나지 않는 현재 상태에서 다음으로 확정되는 변 하나. 울타리 확정을 X 확정보다 먼저 고른다.
     *
     * @return {변 번호, FENCE 또는 CROSS}
     */
    public Optional<int[]> nextDeduction(byte[] current) {
        byte[] state = current.clone();
        var pass = new Pass(state);
        pass.recordDeductions();
        if (!pass.run(-1)) return Optional.empty();
        if (pass.firstFence >= 0) return Optional.of(new int[] {pass.firstFence, FENCE});
        if (pass.firstCross >= 0) return Optional.of(new int[] {pass.firstCross, CROSS});
        for (int e = 0; e < state.length; e++) {
            if (state[e] != UNKNOWN) continue;
            for (byte value : new byte[] {FENCE, CROSS}) {
                byte[] trial = state.clone();
                trial[e] = value;
                if (!new Pass(trial).run(e)) return Optional.of(new int[] {e, value == FENCE ? CROSS : FENCE});
            }
        }
        return Optional.empty();
    }

    /** 앞보기로 변 하나 이상을 확정하고 다시 규칙을 적용한다. 더 확정할 수 없거나 모순이면 false. */
    private boolean lookaheadStep(byte[] state) {
        boolean progressed = false;
        for (int e = 0; e < state.length; e++) {
            if (state[e] != UNKNOWN) continue;
            for (byte value : new byte[] {FENCE, CROSS}) {
                byte[] trial = state.clone();
                trial[e] = value;
                if (new Pass(trial).run(e)) continue;
                state[e] = value == FENCE ? CROSS : FENCE;
                if (!new Pass(state).run(e)) return false;
                progressed = true;
                break;
            }
        }
        return progressed;
    }

    private static boolean complete(byte[] state) {
        for (byte value : state) if (value == UNKNOWN) return false;
        return true;
    }

    /** 울타리가 하나의 고리를 이루고 모든 숫자를 만족하는지. */
    public boolean isSingleLoop(byte[] state) {
        for (int cell = 0; cell < grid.cellCount(); cell++) {
            if (clues[cell] < 0) continue;
            int on = 0;
            for (int e : grid.cellEdges(cell)) if (state[e] == FENCE) on++;
            if (on != clues[cell]) return false;
        }
        int start = -1;
        int total = 0;
        for (int vertex = 0; vertex < grid.vertexCount(); vertex++) {
            int degree = 0;
            for (int e : grid.vertexEdges(vertex)) if (state[e] == FENCE) degree++;
            if (degree != 0 && degree != 2) return false;
            if (degree == 2 && start < 0) start = vertex;
        }
        for (byte value : state) if (value == FENCE) total++;
        if (start < 0) return false;
        // 한 점에서 출발해 고리를 따라 돌아온 변 수가 전체 울타리 수와 같아야 한 고리다.
        int previousEdge = -1;
        int vertex = start;
        int walked = 0;
        do {
            int next = -1;
            for (int e : grid.vertexEdges(vertex))
                if (state[e] == FENCE && e != previousEdge) {
                    next = e;
                    break;
                }
            int[] ends = grid.edgeVertices(next);
            vertex = ends[0] == vertex ? ends[1] : ends[0];
            previousEdge = next;
            walked++;
        } while (vertex != start && walked <= total);
        return walked == total;
    }

    /** 규칙을 고정점까지 반복 적용하는 한 번의 전파. 바뀐 변 주변만 다시 확인한다. */
    private final class Pass {
        private final byte[] state;
        private final boolean[] dirtyCell = new boolean[grid.cellCount()];
        private final boolean[] dirtyVertex = new boolean[grid.vertexCount()];
        private final int[] cellQueue = new int[grid.cellCount()];
        private final int[] vertexQueue = new int[grid.vertexCount()];
        private int cellHead;
        private int cellTail;
        private int vertexHead;
        private int vertexTail;
        private int cellSize;
        private int vertexSize;
        private boolean record;
        int firstFence = -1;
        int firstCross = -1;

        Pass(byte[] state) {
            this.state = state;
        }

        void recordDeductions() {
            record = true;
        }

        /** startEdge가 -1이면 전체를, 아니면 그 변 주변부터 확인한다. 모순이면 false. */
        boolean run(int startEdge) {
            if (startEdge < 0) {
                for (int c = 0; c < grid.cellCount(); c++) markCell(c);
                for (int v = 0; v < grid.vertexCount(); v++) markVertex(v);
            } else {
                touch(startEdge);
            }
            while (true) {
                while (cellSize > 0 || vertexSize > 0) {
                    if (cellSize > 0 && !checkCell(popCell())) return false;
                    if (vertexSize > 0 && !checkVertex(popVertex())) return false;
                }
                int loop = checkLoops();
                if (loop < 0) return false;
                if (loop == 0) return true;
            }
        }

        private boolean set(int edge, byte value) {
            if (state[edge] == value) return true;
            if (state[edge] != UNKNOWN) return false;
            state[edge] = value;
            if (record) {
                if (value == FENCE && firstFence < 0) firstFence = edge;
                if (value == CROSS && firstCross < 0) firstCross = edge;
            }
            touch(edge);
            return true;
        }

        private void touch(int edge) {
            for (int c : grid.edgeCells(edge)) markCell(c);
            for (int v : grid.edgeVertices(edge)) markVertex(v);
        }

        private boolean checkCell(int cell) {
            int clue = clues[cell];
            if (clue < 0) return true;
            int on = 0;
            int unknown = 0;
            for (int e : grid.cellEdges(cell)) {
                if (state[e] == FENCE) on++;
                else if (state[e] == UNKNOWN) unknown++;
            }
            if (on > clue || on + unknown < clue) return false;
            if (unknown == 0) return true;
            byte fill = on == clue ? CROSS : on + unknown == clue ? FENCE : UNKNOWN;
            if (fill == UNKNOWN) return true;
            for (int e : grid.cellEdges(cell)) if (state[e] == UNKNOWN && !set(e, fill)) return false;
            return true;
        }

        private boolean checkVertex(int vertex) {
            int on = 0;
            int unknown = 0;
            int lastUnknown = -1;
            for (int e : grid.vertexEdges(vertex)) {
                if (state[e] == FENCE) on++;
                else if (state[e] == UNKNOWN) {
                    unknown++;
                    lastUnknown = e;
                }
            }
            if (on > 2 || (on == 1 && unknown == 0)) return false;
            if (unknown == 0) return true;
            if (on == 2) {
                for (int e : grid.vertexEdges(vertex)) if (state[e] == UNKNOWN && !set(e, CROSS)) return false;
            } else if (unknown == 1) {
                return set(lastUnknown, on == 1 ? FENCE : CROSS);
            }
            return true;
        }

        /** 고리 규칙. 모순이면 -1, 변화 없으면 0, 변을 확정했으면 1. */
        private int checkLoops() {
            int[] parent = new int[grid.vertexCount()];
            int[] edges = new int[grid.vertexCount()];
            for (int v = 0; v < parent.length; v++) parent[v] = v;
            int total = 0;
            int closedRoot = -1;
            for (int e = 0; e < state.length; e++) {
                if (state[e] != FENCE) continue;
                total++;
                int[] ends = grid.edgeVertices(e);
                int a = find(parent, ends[0]);
                int b = find(parent, ends[1]);
                if (a == b) {
                    edges[a]++;
                    closedRoot = a;
                } else {
                    parent[a] = b;
                    edges[b] += edges[a] + 1;
                }
            }
            if (closedRoot >= 0) {
                // 고리가 닫혔다면 그것이 유일한 울타리여야 하고 나머지 변은 모두 X다.
                if (edges[find(parent, closedRoot)] != total) return -1;
                boolean changed = false;
                for (int e = 0; e < state.length; e++)
                    if (state[e] == UNKNOWN) {
                        if (!set(e, CROSS)) return -1;
                        changed = true;
                    }
                return changed ? 1 : 0;
            }
            boolean changed = false;
            for (int e = 0; e < state.length; e++) {
                if (state[e] != UNKNOWN) continue;
                int[] ends = grid.edgeVertices(e);
                int root = find(parent, ends[0]);
                if (root != find(parent, ends[1])) continue;
                if (edges[root] == total && cluesSatisfiedWith(e)) continue;
                if (!set(e, CROSS)) return -1;
                changed = true;
            }
            return changed ? 1 : 0;
        }

        private boolean cluesSatisfiedWith(int edge) {
            int[] around = grid.edgeCells(edge);
            for (int cell = 0; cell < grid.cellCount(); cell++) {
                if (clues[cell] < 0) continue;
                int on = 0;
                for (int e : grid.cellEdges(cell)) if (state[e] == FENCE) on++;
                for (int c : around) if (c == cell) on++;
                if (on != clues[cell]) return false;
            }
            return true;
        }

        private void markCell(int cell) {
            if (dirtyCell[cell]) return;
            dirtyCell[cell] = true;
            cellQueue[cellTail] = cell;
            cellTail = (cellTail + 1) % cellQueue.length;
            cellSize++;
        }

        private void markVertex(int vertex) {
            if (dirtyVertex[vertex]) return;
            dirtyVertex[vertex] = true;
            vertexQueue[vertexTail] = vertex;
            vertexTail = (vertexTail + 1) % vertexQueue.length;
            vertexSize++;
        }

        private int popCell() {
            int cell = cellQueue[cellHead];
            cellHead = (cellHead + 1) % cellQueue.length;
            cellSize--;
            dirtyCell[cell] = false;
            return cell;
        }

        private int popVertex() {
            int vertex = vertexQueue[vertexHead];
            vertexHead = (vertexHead + 1) % vertexQueue.length;
            vertexSize--;
            dirtyVertex[vertex] = false;
            return vertex;
        }
    }

    private static int find(int[] parent, int v) {
        while (parent[v] != v) {
            parent[v] = parent[parent[v]];
            v = parent[v];
        }
        return v;
    }

    /** 디버그·테스트용 상태 문자열('0' 미정, '1' 울타리, '2' X). */
    static String format(byte[] state) {
        var chars = new char[state.length];
        for (int i = 0; i < state.length; i++) chars[i] = (char) ('0' + state[i]);
        return new String(chars);
    }
}
