package com.donggree.mystery.internal.domain;

import com.donggree.mystery.internal.domain.MysteryData.*;
import java.time.LocalDate;

/**
 * 비회원의 오늘 진행. 서버에 저장하지 않고 암호화한 토큰으로만 오가며, 통계·스트릭·포인트는 없다.
 *
 * <p>추리 판정·단서 후보 줄이기는 회원 진행({@link MysteryPlayer})과 같은 규칙을 따른다.
 */
public record MysteryGuestProgress(LocalDate gameDate, Status status, Session session) {
    public static MysteryGuestProgress fresh(LocalDate date) {
        return new MysteryGuestProgress(date, Status.NOT_STARTED, Session.empty());
    }

    public MysteryGuestProgress start(CaseData data) {
        if (status != Status.NOT_STARTED) return this;
        return new MysteryGuestProgress(gameDate, Status.IN_PROGRESS, Session.start(data));
    }

    public MysteryGuestProgress record(Attempt attempt) {
        if (status != Status.IN_PROGRESS) throw new IllegalStateException("진행 중인 판에만 추리를 기록할 수 있습니다");
        var next = attempt.clue() == null ? session : session.narrow(attempt.clue());
        next = next.append(attempt);
        var nextStatus =
                attempt.correct() ? Status.WON : next.attempts().size() == 10 ? Status.LOST : Status.IN_PROGRESS;
        return new MysteryGuestProgress(gameDate, nextStatus, next);
    }

    public boolean finished() {
        return status == Status.WON || status == Status.LOST;
    }
}
