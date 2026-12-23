package com.donggree.commute.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

import com.donggree.commute.internal.application.readmodel.EscalatorReadModel;
import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorStatus.Source;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.UserLookupService;
import com.donggree.user.WriteAccess;
import com.donggree.user.event.MemberWithdrawnEvent;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Optional;
import org.awaitility.Awaitility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** 제보와 공식 상태가 함께 조회되는지 실제 DB로 확인한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.jpa.show-sql=false")
class EscalatorFlowTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 2, 9, 0);

    @Autowired
    private EscalatorService service;

    @Autowired
    private OfficialEscalatorBoard board;

    @Autowired
    private CommuteMemberWithdrawnListener withdrawnListener;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockitoBean
    private OfficialEscalatorClient client;

    @MockitoBean
    private UserLookupService userLookupService;

    @MockitoBean
    private CommuteClock clock;

    @BeforeEach
    void reset() {
        jdbcTemplate.execute("TRUNCATE escalator_report");
        given(clock.now()).willReturn(NOW);
        given(userLookupService.findWriteAccess(anyLong())).willReturn(WriteAccess.ALLOWED);
        given(client.fetchStopped()).willReturn(Optional.of(Map.of()));
        board.refresh();
    }

    @Test
    void 여러_번_눌러도_한_명으로_세고_마지막_상태를_내_제보로_준다() {
        service.report(1L, Escalator.DONGGUK_6, false);
        service.report(1L, Escalator.DONGGUK_6, true);
        service.report(2L, Escalator.DONGGUK_6, true);

        EscalatorReadModel mine = find(1L);
        assertThat(mine.status().stopped()).isTrue();
        assertThat(mine.status().stoppedCount()).isEqualTo(2);
        assertThat(mine.status().runningCount()).isZero();
        assertThat(mine.myReport()).isTrue();
        assertThat(find(3L).myReport()).isNull();
        assertThat(service.getEscalators(1L).getFirst().status().source()).isEqualTo(Source.NONE);
    }

    @Test
    void 세_시간이_지난_제보는_빼고_공식_상태로_돌아간다() {
        given(client.fetchStopped()).willReturn(Optional.of(Map.of(Escalator.DONGGUK_6, false)));
        service.report(1L, Escalator.DONGGUK_6, true);

        given(clock.now()).willReturn(NOW.plusHours(3));
        board.refresh();
        assertThat(find(1L).status().source()).isEqualTo(Source.OFFICIAL);
        assertThat(find(1L).status().stopped()).isFalse();
        assertThat(find(1L).myReport()).isNull();

        given(clock.now()).willReturn(NOW.plusHours(3).plusSeconds(1));
        assertThat(service.deleteExpired()).isEqualTo(1);
    }

    @Test
    void 공식_조회가_실패하면_마지막_상태를_두_시간까지만_쓴다() {
        given(client.fetchStopped()).willReturn(Optional.of(Map.of(Escalator.DONGGUK_6, true)));
        board.refresh();
        given(client.fetchStopped()).willReturn(Optional.empty());
        given(clock.now()).willReturn(NOW.plusHours(2));
        board.refresh();
        assertThat(find(1L).status().stopped()).isTrue();

        given(clock.now()).willReturn(NOW.plusHours(2).plusSeconds(1));
        assertThat(find(1L).status().stopped()).isNull();
    }

    @Test
    void 인증하지_않은_회원은_제보하지_못하고_탈퇴하면_제보를_지운다() {
        given(userLookupService.findWriteAccess(9L)).willReturn(WriteAccess.STUDENT_VERIFICATION_REQUIRED);
        assertThatThrownBy(() -> service.report(9L, Escalator.DONGGUK_6, true)).isInstanceOf(GeneralException.class);

        service.report(1L, Escalator.DONGGUK_6, true);
        withdrawnListener.on(new MemberWithdrawnEvent(1L));
        // 탈퇴 처리는 비동기라 끝날 때까지 기다린다.
        Awaitility.await()
                .untilAsserted(() -> assertThat(find(2L).status().source()).isEqualTo(Source.NONE));
    }

    private EscalatorReadModel find(Long memberId) {
        return service.getEscalators(memberId).stream()
                .filter(item -> item.escalator() == Escalator.DONGGUK_6)
                .findFirst()
                .orElseThrow();
    }
}
