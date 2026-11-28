package com.donggree.fence.internal.application;

import com.donggree.fence.internal.application.readmodel.FenceStatisticsReadModel;
import com.donggree.fence.internal.domain.FencePlayer;
import com.donggree.fence.internal.domain.FencePlayerRepository;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 회원 통계 조회. 기록이 없으면 0으로 보여주고 행을 만들지 않는다. */
@Service
@RequiredArgsConstructor
public class FenceQueryService {
    private final FencePlayerRepository players;
    private final FenceClock clock;

    @Transactional(readOnly = true)
    public FenceStatisticsReadModel statistics(Long memberId) {
        var today = clock.today();
        return players.findById(memberId)
                .map(player -> of(player, today))
                .orElseGet(() -> new FenceStatisticsReadModel(0, 0, null, null, null, false));
    }

    FenceStatisticsReadModel of(FencePlayer player, LocalDate today) {
        return new FenceStatisticsReadModel(
                player.streakOn(today),
                player.getTotalSolved(),
                player.getBestSeconds5(),
                player.getBestSeconds7(),
                player.getBestSeconds10(),
                player.solvedOn(today));
    }
}
