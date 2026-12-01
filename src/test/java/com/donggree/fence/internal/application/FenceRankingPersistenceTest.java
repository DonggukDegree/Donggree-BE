package com.donggree.fence.internal.application;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.given;

import com.donggree.fence.internal.domain.FencePlayer;
import com.donggree.fence.internal.domain.FencePlayerRepository;
import com.donggree.fence.internal.infrastructure.JpaFenceRankingQueries;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.*;

/** 실제 PostgreSQL에서 크기별 최고 기록 보유자 중 상위 퍼센트를 집계한다. */
@DataJpaTest
@Import({FenceQueryService.class, JpaFenceRankingQueries.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class FenceRankingPersistenceTest {
    @Autowired
    FenceQueryService queries;

    @Autowired
    FencePlayerRepository players;

    @MockitoBean
    FenceClock clock;

    final LocalDate day = LocalDate.of(2026, 12, 1);

    @BeforeEach
    void setup() {
        given(clock.today()).willReturn(day);
    }

    @AfterEach
    void clean() {
        players.deleteAll();
    }

    void player(long memberId, int size, int seconds) {
        var player = new FencePlayer(memberId);
        player.recordSolve(UUID.randomUUID(), day, size, seconds, true);
        players.save(player);
    }

    @Test
    void 같은_크기_기록_보유자_중_상위_퍼센트를_계산하고_다른_크기는_섞지_않는다() {
        int[] times = {30, 45, 60, 60, 90, 120, 150, 200, 240, 300};
        for (int i = 0; i < times.length; i++) player(i + 1, 5, times[i]);
        player(100, 7, 10);
        assertThat(queries.statistics(1L).topPercent5()).isEqualTo(10);
        assertThat(queries.statistics(3L).topPercent5()).isEqualTo(30);
        assertThat(queries.statistics(4L).topPercent5()).as("동률은 같은 순위").isEqualTo(30);
        assertThat(queries.statistics(10L).topPercent5()).isEqualTo(100);
        assertThat(queries.statistics(1L).topPercent7()).as("기록 없음").isNull();
        assertThat(queries.statistics(100L).topPercent7()).as("보유자 1명").isNull();
        assertThat(queries.statistics(999L).topPercent5()).as("기록 없는 회원").isNull();
    }
}
