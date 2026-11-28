package com.donggree.fence.internal.application.readmodel;

import java.util.List;

/** @param clues 칸마다 0~3, 빈칸은 null(행 우선) */
public record FencePuzzleReadModel(int size, List<Integer> clues, String token, int maxHints) {}
