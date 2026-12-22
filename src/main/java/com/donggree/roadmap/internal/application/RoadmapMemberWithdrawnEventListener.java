package com.donggree.roadmap.internal.application;

import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/** 회원 탈퇴 시 수강 로드맵을 지운다. 재처리되어도 결과가 같다(멱등). */
@Component
@RequiredArgsConstructor
public class RoadmapMemberWithdrawnEventListener {

    private final RoadmapRepository roadmapRepository;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        roadmapRepository.deleteByMember(event.memberId());
    }
}
