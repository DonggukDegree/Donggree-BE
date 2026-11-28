package com.donggree.fence.internal.application.readmodel;

/** 크기별 최고 기록은 힌트 없이 완성한 판의 풀이 초, 없으면 null. */
public record FenceStatisticsReadModel(
        int currentStreak,
        int totalSolved,
        Integer bestSeconds5,
        Integer bestSeconds7,
        Integer bestSeconds10,
        boolean solvedToday) {}
