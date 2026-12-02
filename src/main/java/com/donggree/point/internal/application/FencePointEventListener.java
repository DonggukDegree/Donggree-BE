package com.donggree.point.internal.application;

import com.donggree.fence.event.FenceSolvedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** 판 완성 기록과 보상을 함께 커밋한다. 적립 실패 시 완성 기록도 롤백해 같은 요청으로 재시도할 수 있다. */
@Component
@RequiredArgsConstructor
public class FencePointEventListener {
    private final PointRewardService rewards;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void on(FenceSolvedEvent event) {
        rewards.rewardFenceSolved(event.memberId(), event.solvedDate());
    }
}
