package com.donggree.fence.internal.application.readmodel;

/**
 * 크기별 최고 기록은 힌트 없이 완성한 판의 풀이 초, 없으면 null.
 * 상위 퍼센트는 같은 크기 기록 보유 회원 중 순위(1~100), 기록이 없거나 보유자가 적으면 null.
 */
public record FenceStatisticsReadModel(
        int currentStreak,
        int totalSolved,
        Integer bestSeconds5,
        Integer bestSeconds7,
        Integer bestSeconds10,
        boolean solvedToday,
        Integer topPercent5,
        Integer topPercent7,
        Integer topPercent10) {}
