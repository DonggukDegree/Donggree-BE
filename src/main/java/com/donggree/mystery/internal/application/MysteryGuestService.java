package com.donggree.mystery.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.mystery.internal.application.command.MysteryGuestGuessCommand;
import com.donggree.mystery.internal.application.exception.MysteryErrorCode;
import com.donggree.mystery.internal.application.readmodel.MysteryGuestReadModel;
import com.donggree.mystery.internal.domain.*;
import com.donggree.mystery.internal.domain.MysteryData.*;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * 비회원 플레이. 회원과 같은 오늘의 사건을 같은 규칙으로 풀지만, 진행은 암호화 토큰으로만 주고받고 DB에 남기지 않는다.
 * 스트릭·통계·포인트는 없으며, 정답 해결 이벤트도 발행하지 않는다.
 */
@Service
@RequiredArgsConstructor
public class MysteryGuestService {
    private final MysteryCaseService cases;
    private final MysteryCalendar clock;
    private final MysteryGuestTokens tokens;
    private final SecureRandom random = new SecureRandom();

    /** 오늘 날짜의 유효한 토큰이면 이어서, 아니면(없음·위변조·지난 날짜) 새 진행으로 보여준다. */
    public MysteryGuestReadModel today(String progressToken) {
        var date = clock.today();
        return view(cases.getOrCreate(date), restore(progressToken, date));
    }

    public MysteryGuestReadModel submit(MysteryGuestGuessCommand command) {
        var date = clock.today();
        if (!date.equals(command.gameDate())) throw new GeneralException(MysteryErrorCode.DATE_CHANGED);
        var progress = restore(command.progressToken(), date);
        var daily = cases.getOrCreate(date);
        var data = daily.getData();
        if (progress.finished()) throw new GeneralException(MysteryErrorCode.FINISHED);
        if (!data.contains(command.guess())) throw new GeneralException(MysteryErrorCode.INVALID_OPTION);
        if (progress.session().attempts().stream().anyMatch(a -> a.guess().equals(command.guess())))
            throw new GeneralException(MysteryErrorCode.DUPLICATE);
        progress = progress.start(data);
        int number = progress.session().attempts().size() + 1;
        boolean correct = data.answer().equals(command.guess());
        Clue clue = correct || number == 10
                ? null
                : MysteryClues.generate(data, progress.session(), command.guess(), number, random);
        progress = progress.record(new Attempt(UUID.randomUUID(), command.guess(), correct, clue));
        return view(daily, progress);
    }

    private MysteryGuestProgress restore(String token, LocalDate date) {
        if (token == null || token.isBlank()) return MysteryGuestProgress.fresh(date);
        return tokens.open(token)
                .filter(progress -> progress.gameDate().equals(date))
                .orElseGet(() -> MysteryGuestProgress.fresh(date));
    }

    private MysteryGuestReadModel view(DailyMysteryCase daily, MysteryGuestProgress progress) {
        return new MysteryGuestReadModel(MysteryView.ofGuest(daily, progress), tokens.seal(progress));
    }
}
