package com.donggree;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.doThrow;

import com.donggree.fence.internal.application.FenceCommandService;
import com.donggree.fence.internal.application.FencePuzzleService;
import com.donggree.fence.internal.application.FenceQueryService;
import com.donggree.fence.internal.application.FenceTicketCodec;
import com.donggree.fence.internal.application.command.FenceCompletionCommand;
import com.donggree.fence.internal.application.command.FenceHintCommand;
import com.donggree.fence.internal.application.exception.FenceErrorCode;
import com.donggree.fence.internal.domain.FencePlayerRepository;
import com.donggree.fence.internal.infrastructure.SystemFenceClock;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.point.internal.application.PointQueryService;
import com.donggree.point.internal.application.PointRewardService;
import com.donggree.point.internal.domain.PointHistoryRepository;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

/** 실제 판 발급·완성 처리와 포인트 모듈 사이의 하루 1회 적립·중복 방지·롤백 계약 검증. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.jpa.show-sql=false")
class FencePointRewardIntegrationTest {
    @Autowired
    FencePuzzleService puzzles;

    @Autowired
    FenceCommandService commands;

    @Autowired
    FenceQueryService queries;

    @Autowired
    FenceTicketCodec codec;

    @Autowired
    FencePlayerRepository players;

    @Autowired
    PointQueryService points;

    @Autowired
    PointHistoryRepository histories;

    @MockitoBean
    SystemFenceClock clock;

    @MockitoSpyBean
    PointRewardService rewards;

    final AtomicReference<Instant> now = new AtomicReference<>(Instant.parse("2026-11-28T03:00:00Z"));
    final AtomicReference<LocalDate> today = new AtomicReference<>(LocalDate.of(2026, 11, 28));

    @BeforeEach
    void setup() {
        given(clock.now()).willAnswer(i -> now.get());
        given(clock.today()).willAnswer(i -> today.get());
    }

    @AfterEach
    void clean() {
        histories.deleteAll();
        players.deleteAll();
    }

    void wait(int seconds) {
        now.set(now.get().plus(Duration.ofSeconds(seconds)));
    }

    String solved(String token) {
        boolean[] solution = codec.decode(token).orElseThrow().puzzle().solution();
        var state = new StringBuilder();
        for (boolean fence : solution) state.append(fence ? '1' : '2');
        return state.toString();
    }

    @Test
    void 하루에_여러_판을_풀어도_10P는_한_번이고_다음_날_다시_적립한다() {
        var first = puzzles.issue(5).token();
        wait(42);
        var result = commands.complete(1L, new FenceCompletionCommand(first, solved(first), null));
        assertThat(result.elapsedSeconds()).isEqualTo(42);
        assertThat(result.newRecord()).isTrue();
        assertThat(result.solvedDate()).isEqualTo(today.get());
        var second = puzzles.issue(7).token();
        wait(90);
        commands.complete(1L, new FenceCompletionCommand(second, solved(second), null));
        assertThat(points.getTotalPoints(1L)).isEqualTo(10);
        var stats = queries.statistics(1L);
        assertThat(stats.totalSolved()).isEqualTo(2);
        assertThat(stats.currentStreak()).isEqualTo(1);
        assertThat(stats.bestSeconds5()).isEqualTo(42);
        assertThat(stats.bestSeconds7()).isEqualTo(90);
        assertThat(stats.solvedToday()).isTrue();

        today.set(today.get().plusDays(1));
        var third = puzzles.issue(10).token();
        wait(300);
        commands.complete(1L, new FenceCompletionCommand(third, solved(third), null));
        assertThat(points.getTotalPoints(1L)).isEqualTo(20);
        assertThat(queries.statistics(1L).currentStreak()).isEqualTo(2);
    }

    @Test
    void 서버에_늦게_도착해도_제출한_시간을_응답과_최고_기록에_쓴다() {
        var token = puzzles.issue(5).token();
        wait(47);
        var command = new FenceCompletionCommand(token, solved(token), 41);

        var result = commands.complete(1L, command);
        assertThat(result.elapsedSeconds()).isEqualTo(41);
        assertThat(result.newRecord()).isTrue();
        assertThat(result.statistics().bestSeconds5()).isEqualTo(41);
        assertThat(queries.statistics(1L).bestSeconds5()).isEqualTo(41);

        wait(20);
        var again = commands.complete(1L, command);
        assertThat(again.elapsedSeconds()).isEqualTo(41);
        assertThat(again.newRecord()).isFalse();
        assertThat(again.statistics().totalSolved()).isEqualTo(1);
        assertThat(points.getTotalPoints(1L)).isEqualTo(10);
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 48})
    void 허용_범위_밖의_시간은_기록하지_않는다(int seconds) {
        var token = puzzles.issue(5).token();
        wait(47);

        assertThatThrownBy(() -> commands.complete(1L, new FenceCompletionCommand(token, solved(token), seconds)))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(FenceErrorCode.INVALID_ELAPSED));
        assertThat(queries.statistics(1L).totalSolved()).isZero();
        assertThat(points.getTotalPoints(1L)).isZero();
    }

    @Test
    void 같은_판을_다시_보내면_기록과_적립을_두_번_하지_않는다() {
        var token = puzzles.issue(5).token();
        wait(30);
        var command = new FenceCompletionCommand(token, solved(token), null);
        commands.complete(1L, command);
        var again = commands.complete(1L, command);
        assertThat(again.newRecord()).isFalse();
        assertThat(again.statistics().totalSolved()).isEqualTo(1);
        // 다른 판을 사이에 풀어도 예전 판은 다시 세지 않는다.
        var other = puzzles.issue(5).token();
        wait(30);
        commands.complete(1L, new FenceCompletionCommand(other, solved(other), null));
        assertThat(commands.complete(1L, command).statistics().totalSolved()).isEqualTo(2);
        assertThat(points.getTotalPoints(1L)).isEqualTo(10);
    }

    @Test
    void 정답과_다르거나_너무_빨리_보낸_완성은_받지_않는다() {
        var token = puzzles.issue(5).token();
        wait(30);
        var wrong = solved(token).replaceFirst("1", "2");
        assertThatThrownBy(() -> commands.complete(1L, new FenceCompletionCommand(token, wrong, null)))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(FenceErrorCode.NOT_SOLVED));
        var fast = puzzles.issue(10).token();
        wait(2);
        assertThatThrownBy(() -> commands.complete(1L, new FenceCompletionCommand(fast, solved(fast), null)))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(FenceErrorCode.NOT_SOLVED));
        assertThat(players.findById(1L)).isEmpty();
        assertThat(points.getTotalPoints(1L)).isZero();
    }

    @Test
    void 힌트는_판당_세_번이고_힌트를_쓴_판은_최고_기록에_남기지_않는다() {
        var issued = puzzles.issue(7);
        var empty = "0".repeat(2 * 7 * 8);
        for (int i = 1; i <= 3; i++)
            assertThat(puzzles.hint(new FenceHintCommand(issued.token(), empty)).hintsRemaining())
                    .isEqualTo(3 - i);
        assertThatThrownBy(() -> puzzles.hint(new FenceHintCommand(issued.token(), empty)))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(FenceErrorCode.HINT_LIMIT));
        wait(60);
        var result = commands.complete(1L, new FenceCompletionCommand(issued.token(), solved(issued.token()), 54));
        assertThat(result.hintsUsed()).isEqualTo(3);
        assertThat(result.newRecord()).isFalse();
        assertThat(result.statistics().bestSeconds7()).isNull();
        assertThat(result.statistics().totalSolved()).isEqualTo(1);
    }

    @Test
    void 하루가_지난_판은_힌트와_완성을_받지_않는다() {
        var token = puzzles.issue(5).token();
        wait(24 * 3600 + 1);
        assertThatThrownBy(() -> commands.complete(1L, new FenceCompletionCommand(token, solved(token), null)))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(FenceErrorCode.EXPIRED));
    }

    @Test
    void 적립에_실패하면_완성_기록도_롤백되어_같은_요청으로_다시_처리된다() {
        var token = puzzles.issue(5).token();
        wait(30);
        var command = new FenceCompletionCommand(token, solved(token), null);
        doThrow(new IllegalStateException("point down")).when(rewards).rewardFenceSolved(eq(1L), any());
        assertThatThrownBy(() -> commands.complete(1L, command)).isInstanceOf(IllegalStateException.class);
        assertThat(queries.statistics(1L).totalSolved()).isZero();
        org.mockito.Mockito.reset(rewards);
        assertThat(commands.complete(1L, command).statistics().totalSolved()).isEqualTo(1);
        assertThat(points.getTotalPoints(1L)).isEqualTo(10);
    }
}
