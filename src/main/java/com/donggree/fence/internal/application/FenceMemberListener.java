package com.donggree.fence.internal.application;

import com.donggree.fence.internal.domain.FencePlayerRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 탈퇴 회원의 울타리치기 통계를 지운다. */
@Component
@RequiredArgsConstructor
public class FenceMemberListener {
    private final FencePlayerRepository players;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        players.deleteById(event.memberId());
    }
}
