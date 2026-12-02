package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.readmodel.FenceStatisticsReadModel;
import java.util.List;

/**
 * @param records 크기별 최고 기록(힌트 없이 완성한 판의 풀이 초, 없으면 null)
 * @param solvedToday 오늘 한 판 이상 완성했는지(오늘의 10P 적립 여부와 같다)
 */
public record FenceStatisticsResponse(
        int currentStreak, int totalSolved, List<SizeRecord> records, boolean solvedToday) {
    /** @param topPercent 같은 크기 기록 보유 회원 중 상위 퍼센트(1~100), 기록이 없거나 보유자가 적으면 null */
    public record SizeRecord(int size, Integer bestSeconds, Integer topPercent) {}

    public static FenceStatisticsResponse from(FenceStatisticsReadModel model) {
        return new FenceStatisticsResponse(
                model.currentStreak(),
                model.totalSolved(),
                List.of(
                        new SizeRecord(5, model.bestSeconds5(), model.topPercent5()),
                        new SizeRecord(7, model.bestSeconds7(), model.topPercent7()),
                        new SizeRecord(10, model.bestSeconds10(), model.topPercent10())),
                model.solvedToday());
    }
}
