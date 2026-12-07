package com.donggree.transcript.internal.application;

import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * user 모듈의 회원 탈퇴 이벤트를 수신하여 해당 회원의 성적표를 정리하는 이벤트 핸들러.
 *
 * <p>탈퇴는 데이터 복원이 아닌 파기를 의도하므로(재가입 시 새 회원처럼 시작),
 * 회원의 성적표를 물리 삭제한다. 성적표(raw_data·학점·평점 등)는 민감한 개인정보이므로
 * 지금 성적표뿐 아니라 다시 올려 숨겨진(소프트 삭제된) 이전 성적표와 수강 이력까지 복구 불가능하게 파기하며,
 * 재가입 시 member_id 충돌도 함께 방지한다.
 *
 * <p>삭제 전에 가장 최근 성적표의 수강 내역은 개인을 알 수 없는 익명 수강 기록으로 복사해 통계에 쓴다
 * (회원·성적·시각 정보 제외). 복사와 삭제는 같은 트랜잭션에서 처리된다.
 *
 * <p>남은 행이 없으면 아무것도 복사·삭제하지 않으므로 이벤트가 재처리되어도 안전하다(멱등).
 */
@Component
@RequiredArgsConstructor
public class TranscriptMemberWithdrawnEventListener {

    private final TranscriptRepository transcriptRepository;

    @ApplicationModuleListener
    void on(MemberWithdrawnEvent event) {
        transcriptRepository.copyLatestCourseRecordsAnonymouslyByMemberId(event.memberId());
        transcriptRepository.deleteAllCourseRecordsIncludingDeletedByMemberId(event.memberId());
        transcriptRepository.deleteAllIncludingDeletedByMemberId(event.memberId());
    }
}
