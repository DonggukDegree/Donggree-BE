package com.donggree.fence.internal.domain;

import java.util.List;

/**
 * n×n 칸 격자의 변·점 번호 규칙.
 *
 * <p>변 번호는 가로변(행 0..n × 열 0..n-1)을 먼저, 세로변(행 0..n-1 × 열 0..n)을 뒤에 둔다. 점 번호는 행 × (n+1) + 열이다.
 * FE와 같은 순서를 써서 울타리 상태를 한 줄 문자열로 주고받는다.
 */
public final class FenceGrid {
    /** 제공하는 판 크기. 난이도 구분 없이 크기로만 나눈다. */
    public static final List<Integer> SIZES = List.of(5, 7, 10);

    private final int size;
    private final int edgeCount;
    private final int[][] cellEdges;
    private final int[][] vertexEdges;
    private final int[][] edgeVertices;
    private final int[][] edgeCells;

    public FenceGrid(int size) {
        if (!SIZES.contains(size)) throw new IllegalArgumentException("지원하지 않는 판 크기: " + size);
        this.size = size;
        int horizontal = (size + 1) * size;
        this.edgeCount = horizontal * 2;
        this.cellEdges = new int[size * size][];
        this.vertexEdges = new int[(size + 1) * (size + 1)][];
        this.edgeVertices = new int[edgeCount][];
        this.edgeCells = new int[edgeCount][];
        for (int r = 0; r < size; r++)
            for (int c = 0; c < size; c++)
                cellEdges[r * size + c] = new int[] {h(r, c), h(r + 1, c), v(r, c), v(r, c + 1)};
        for (int r = 0; r <= size; r++)
            for (int c = 0; c <= size; c++) {
                int count = (c > 0 ? 1 : 0) + (c < size ? 1 : 0) + (r > 0 ? 1 : 0) + (r < size ? 1 : 0);
                int[] edges = new int[count];
                int i = 0;
                if (c > 0) edges[i++] = h(r, c - 1);
                if (c < size) edges[i++] = h(r, c);
                if (r > 0) edges[i++] = v(r - 1, c);
                if (r < size) edges[i] = v(r, c);
                vertexEdges[vertex(r, c)] = edges;
            }
        for (int r = 0; r <= size; r++)
            for (int c = 0; c < size; c++) {
                edgeVertices[h(r, c)] = new int[] {vertex(r, c), vertex(r, c + 1)};
                edgeCells[h(r, c)] = cells(r > 0 ? (r - 1) * size + c : -1, r < size ? r * size + c : -1);
            }
        for (int r = 0; r < size; r++)
            for (int c = 0; c <= size; c++) {
                edgeVertices[v(r, c)] = new int[] {vertex(r, c), vertex(r + 1, c)};
                edgeCells[v(r, c)] = cells(c > 0 ? r * size + c - 1 : -1, c < size ? r * size + c : -1);
            }
    }

    private static int[] cells(int a, int b) {
        if (a < 0) return new int[] {b};
        if (b < 0) return new int[] {a};
        return new int[] {a, b};
    }

    public int size() {
        return size;
    }

    public int cellCount() {
        return size * size;
    }

    public int vertexCount() {
        return (size + 1) * (size + 1);
    }

    public int edgeCount() {
        return edgeCount;
    }

    /** 칸의 위·아래·왼쪽·오른쪽 변. */
    public int[] cellEdges(int cell) {
        return cellEdges[cell];
    }

    public int[] vertexEdges(int vertex) {
        return vertexEdges[vertex];
    }

    public int[] edgeVertices(int edge) {
        return edgeVertices[edge];
    }

    /** 변에 맞닿은 칸(테두리 변은 1개). */
    public int[] edgeCells(int edge) {
        return edgeCells[edge];
    }

    int h(int row, int col) {
        return row * size + col;
    }

    int v(int row, int col) {
        return (size + 1) * size + row * (size + 1) + col;
    }

    int vertex(int row, int col) {
        return row * (size + 1) + col;
    }
}
