package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.readmodel.FenceCompletionReadModel;
import java.time.LocalDate;

/**
 * @param elapsedSeconds 서버가 판을 내준 시각부터 완성까지의 초
 * @param solvedDate 한국 날짜. 포인트 적립 확인(FENCE_SOLVED, yyyyMMdd)에 쓴다.
 */
public record FenceCompletionResponse(
        int size,
        int elapsedSeconds,
        int hintsUsed,
        boolean newRecord,
        LocalDate solvedDate,
        FenceStatisticsResponse statistics) {
    public static FenceCompletionResponse from(FenceCompletionReadModel model) {
        return new FenceCompletionResponse(
                model.size(),
                model.elapsedSeconds(),
                model.hintsUsed(),
                model.newRecord(),
                model.solvedDate(),
                FenceStatisticsResponse.from(model.statistics()));
    }
}
