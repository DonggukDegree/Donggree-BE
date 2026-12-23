package com.donggree.roadmap.internal.application;

import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 졸업 요건을 판정할 학과나 과정이 달라지면 이전 학과 기준으로 담은 과목을 모두 비운다.
 * 신입생이 고른 학과, 과정과 같은 성적표를 처음 올렸으면 계획을 이어서 쓴다.
 * 커밋 뒤에 비우면 새 학과로 담기 시작한 과목까지 지울 수 있어 학과 변경과 같은 트랜잭션에서 처리한다.
 */
@Component
@RequiredArgsConstructor
class RoadmapReportDepartmentEventListener {

    private final RoadmapRepository roadmapRepository;

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    void on(ReportDepartmentChangedEvent event) {
        roadmapRepository.deleteByMemberUnlessDepartment(event.memberId(), event.departmentId(), event.track());
    }
}
