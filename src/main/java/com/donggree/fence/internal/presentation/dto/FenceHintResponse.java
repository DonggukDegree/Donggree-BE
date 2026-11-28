package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.readmodel.FenceHintReadModel;

/** @param kind WRONG(틀린 표시) / FENCE(울타리 자리) / CROSS(울타리가 없는 자리) */
public record FenceHintResponse(int edge, String kind, int hintsUsed, int hintsRemaining) {
    public static FenceHintResponse from(FenceHintReadModel model) {
        return new FenceHintResponse(model.edge(), model.kind(), model.hintsUsed(), model.hintsRemaining());
    }
}
