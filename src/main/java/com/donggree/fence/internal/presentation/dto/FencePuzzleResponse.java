package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.readmodel.FencePuzzleReadModel;
import java.util.List;

/** @param clues 칸마다 0~3, 빈칸 null(행 우선). 정답은 token 안에 암호화돼 있다. */
public record FencePuzzleResponse(int size, List<Integer> clues, String token, int maxHints) {
    public static FencePuzzleResponse from(FencePuzzleReadModel model) {
        return new FencePuzzleResponse(model.size(), model.clues(), model.token(), model.maxHints());
    }
}
