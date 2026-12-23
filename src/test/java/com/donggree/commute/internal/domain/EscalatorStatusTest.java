package com.donggree.commute.internal.domain;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.commute.internal.domain.EscalatorStatus.OfficialStatus;
import com.donggree.commute.internal.domain.EscalatorStatus.Source;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class EscalatorStatusTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2027, 3, 2, 9, 0);

    @Test
    void 제보가_없으면_공식_상태를_따르고_둘_다_없으면_모른다() {
        assertThat(EscalatorStatus.of(List.of(), new OfficialStatus(true, NOW)))
                .isEqualTo(new EscalatorStatus(true, Source.OFFICIAL, 0, 0, NOW));
        assertThat(EscalatorStatus.of(List.of(), null).stopped()).isNull();
    }

    @Test
    void 한_명만_제보해도_공식_상태보다_먼저_보여준다() {
        assertThat(EscalatorStatus.of(reports(true), new OfficialStatus(false, NOW)))
                .isEqualTo(new EscalatorStatus(true, Source.REPORT, 1, 0, NOW));
    }

    @Test
    void 여러_명이_멈췄다고_하면_한_명이_뒤집지_못하고_두_명이면_바뀐다() {
        assertThat(EscalatorStatus.of(reports(false, true, true, true), null))
                .extracting(EscalatorStatus::stopped, EscalatorStatus::stoppedCount, EscalatorStatus::runningCount)
                .containsExactly(true, 3, 1);
        assertThat(EscalatorStatus.of(reports(false, false, true, true, true), null)
                        .stopped())
                .isFalse();
    }

    @Test
    void 의견이_반반이면_최근_제보를_따른다() {
        assertThat(EscalatorStatus.of(reports(false, true), null).stopped()).isFalse();
        assertThat(EscalatorStatus.of(reports(true, false), null).stopped()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
        "동대입구(3), 6번 출입구, true",
        "동대입구, 6번출구, true",
        "동대입구(3), 16번 출입구, false",
        "동대입구(3), 1번 출입구, false",
        "동대입구(3), '오금 방면6-1', false",
        "충무로(3), 6번 출입구, false",
        "서울대입구(2), 6번 출입구, false"
    })
    void 역과_출구가_모두_맞는_곳만_고른다(String station, String position, boolean expected) {
        assertThat(Escalator.DONGGUK_6.matches(station, position)).isEqualTo(expected);
    }

    /** 최신순 제보 */
    private static List<EscalatorReport> reports(boolean... stopped) {
        return IntStream.range(0, stopped.length)
                .mapToObj(index ->
                        EscalatorReport.of((long) index, Escalator.DONGGUK_6, stopped[index], NOW.minusMinutes(index)))
                .toList();
    }
}
