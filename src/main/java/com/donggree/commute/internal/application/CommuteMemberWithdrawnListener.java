package com.donggree.commute.internal.application;

import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 회원이 탈퇴하면 제보를 지운다. 재처리되어도 결과가 같다(멱등). */
@Component
@RequiredArgsConstructor
public class CommuteMemberWithdrawnListener {

    private final EscalatorService escalatorService;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        escalatorService.deleteReportsOfMember(event.memberId());
    }
}
