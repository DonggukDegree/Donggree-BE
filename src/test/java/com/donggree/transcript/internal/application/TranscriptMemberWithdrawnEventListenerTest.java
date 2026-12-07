package com.donggree.transcript.internal.application;

import static org.mockito.Mockito.inOrder;

import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.donggree.user.event.MemberWithdrawnEvent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TranscriptMemberWithdrawnEventListenerTest {

    @InjectMocks
    private TranscriptMemberWithdrawnEventListener listener;

    @Mock
    private TranscriptRepository transcriptRepository;

    @Test
    void 회원_탈퇴_이벤트를_수신하면_최근_수강_내역을_익명_복사한_뒤_이전_성적표까지_수강_이력부터_물리_삭제한다() {
        Long memberId = 1L;

        listener.on(new MemberWithdrawnEvent(memberId));

        InOrder order = inOrder(transcriptRepository);
        order.verify(transcriptRepository).copyLatestCourseRecordsAnonymouslyByMemberId(memberId);
        order.verify(transcriptRepository).deleteAllCourseRecordsIncludingDeletedByMemberId(memberId);
        order.verify(transcriptRepository).deleteAllIncludingDeletedByMemberId(memberId);
    }
}
