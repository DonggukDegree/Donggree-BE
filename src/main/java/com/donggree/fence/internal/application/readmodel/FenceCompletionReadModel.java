package com.donggree.fence.internal.application.readmodel;

import java.time.LocalDate;

/**
 * @param newRecord 이번 판으로 이 크기의 최고 기록을 세웠는지
 * @param solvedDate 완성으로 처리한 한국 날짜. 적립 확인(FENCE_SOLVED, yyyyMMdd) 대상이다.
 */
public record FenceCompletionReadModel(
        int size,
        int elapsedSeconds,
        int hintsUsed,
        boolean newRecord,
        LocalDate solvedDate,
        FenceStatisticsReadModel statistics) {}
