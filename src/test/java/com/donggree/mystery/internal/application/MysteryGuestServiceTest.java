package com.donggree.mystery.internal.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.given;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.mystery.internal.application.command.MysteryGuestGuessCommand;
import com.donggree.mystery.internal.application.exception.MysteryErrorCode;
import com.donggree.mystery.internal.domain.*;
import com.donggree.mystery.internal.domain.MysteryData.*;
import com.donggree.mystery.internal.infrastructure.*;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.*;

/** 비회원은 회원과 같은 오늘의 사건을 같은 규칙으로 풀되, 진행을 저장하지 않고 통계·포인트가 없다. */
@DataJpaTest
@Import({MysteryCaseService.class, MysteryGuestService.class, MysteryCatalog.class, AesMysteryGuestTokens.class})
@ImportAutoConfiguration(JacksonAutoConfiguration.class)
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class MysteryGuestServiceTest {
    @Autowired
    MysteryGuestService guests;

    @Autowired
    DailyMysteryCaseRepository cases;

    @Autowired
    MysteryPlayerRepository players;

    @MockitoBean
    MysteryCalendar clock;

    final LocalDate day = LocalDate.of(2026, 11, 29);

    @BeforeEach
    void setup() {
        given(clock.today()).willReturn(day);
    }

    @AfterEach
    void clean() {
        players.deleteAll();
        cases.deleteAll();
    }

    CaseData data() {
        return cases.findById(day).orElseThrow().getData();
    }

    List<Guess> wrongGuesses(int count) {
        var data = data();
        return data.departments().stream()
                .flatMap(d -> data.buildings().stream()
                        .flatMap(b -> data.methods().stream().map(m -> new Guess(d.id(), b.id(), m.id()))))
                .filter(g -> !g.equals(data.answer()))
                .limit(count)
                .toList();
    }

    @Test
    void 처음_보면_회원과_같은_오늘의_사건을_통계_없이_보여주고_저장하지_않는다() {
        var view = guests.today(null);
        assertThat(view.today().status()).isEqualTo("NOT_STARTED");
        assertThat(view.today().statistics()).isNull();
        assertThat(view.today().answer()).isNull();
        assertThat(view.progressToken()).isNotBlank();
        assertThat(view.today().departments()).hasSize(6);
        assertThat(players.count()).isZero();
    }

    @Test
    void 토큰으로_진행을_이어가고_정답을_맞히면_정답을_공개하며_더_제출할_수_없다() {
        var token = guests.today(null).progressToken();
        var wrong = guests.submit(
                new MysteryGuestGuessCommand(day, token, wrongGuesses(1).get(0)));
        assertThat(wrong.today().attempts()).hasSize(1);
        assertThat(wrong.today().attempts().get(0).clueText()).isNotBlank();
        assertThat(guests.today(wrong.progressToken()).today().attempts()).hasSize(1);

        var won = guests.submit(new MysteryGuestGuessCommand(day, wrong.progressToken(), data().answer()));
        assertThat(won.today().status()).isEqualTo("WON");
        assertThat(won.today().answer()).isNotNull();
        assertThat(won.today().statistics()).isNull();
        assertThatThrownBy(() -> guests.submit(new MysteryGuestGuessCommand(day, won.progressToken(), data().answer())))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(MysteryErrorCode.FINISHED));
        assertThat(players.count()).isZero();
    }

    @Test
    void 같은_조합은_다시_낼_수_없고_열번_틀리면_실패로_끝난다() {
        var token = guests.today(null).progressToken();
        var guesses = wrongGuesses(10);
        var first = guests.submit(new MysteryGuestGuessCommand(day, token, guesses.get(0)));
        assertThatThrownBy(
                        () -> guests.submit(new MysteryGuestGuessCommand(day, first.progressToken(), guesses.get(0))))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(MysteryErrorCode.DUPLICATE));
        token = first.progressToken();
        for (var guess : guesses.subList(1, 10))
            token = guests.submit(new MysteryGuestGuessCommand(day, token, guess))
                    .progressToken();
        var lost = guests.today(token).today();
        assertThat(lost.status()).isEqualTo("LOST");
        assertThat(lost.attempts()).hasSize(10);
        assertThat(lost.attempts().get(9).clueText()).isNull();
        assertThat(lost.answer()).isNotNull();
    }

    @Test
    void 바뀐_토큰이나_지난_날짜의_토큰은_새_진행으로_보고_날짜가_다른_제출은_막는다() {
        guests.today(null);
        var played = guests.submit(
                new MysteryGuestGuessCommand(day, null, wrongGuesses(1).get(0)));
        var token = played.progressToken();
        var tampered = token.substring(0, token.length() - 3) + (token.endsWith("A") ? "BBB" : "AAA");
        assertThat(guests.today(tampered).today().attempts()).isEmpty();

        given(clock.today()).willReturn(day.plusDays(1));
        assertThat(guests.today(token).today().attempts()).isEmpty();
        assertThatThrownBy(() -> guests.submit(
                        new MysteryGuestGuessCommand(day, token, wrongGuesses(1).get(0))))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(MysteryErrorCode.DATE_CHANGED));
    }

    @Test
    void 후보에_없는_선택지는_받지_않는다() {
        assertThatThrownBy(() -> guests.submit(new MysteryGuestGuessCommand(day, null, new Guess("X", "Y", "Z"))))
                .isInstanceOfSatisfying(GeneralException.class, e -> assertThat(e.getCode())
                        .isEqualTo(MysteryErrorCode.INVALID_OPTION));
    }
}
