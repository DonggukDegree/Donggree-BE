package com.donggree.mandalart.internal.application;

import com.donggree.mandalart.internal.domain.MandalartRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 기능을 숨긴 동안에도 탈퇴한 회원의 기록을 파기한다. */
@Component
@RequiredArgsConstructor
public class MandalartMemberWithdrawnListener {
    private final MandalartRepository repository;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        repository.deleteByMember(event.memberId());
    }
}
