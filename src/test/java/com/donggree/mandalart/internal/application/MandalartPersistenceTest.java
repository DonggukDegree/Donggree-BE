package com.donggree.mandalart.internal.application;

import static java.util.Collections.nCopies;
import static org.assertj.core.api.Assertions.*;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.mandalart.internal.application.command.SaveMandalart;
import com.donggree.mandalart.internal.domain.Plan;
import com.donggree.user.event.MemberWithdrawnEvent;
import java.util.ArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@DataJpaTest
@Import({
    JpaAuditingConfig.class,
    QueryDslConfig.class,
    MandalartQueryService.class,
    MandalartCommandService.class,
    MandalartMemberWithdrawnListener.class
})
class MandalartPersistenceTest {
    @Autowired
    private MandalartQueryService query;

    @Autowired
    private MandalartCommandService command;

    @Autowired
    private MandalartMemberWithdrawnListener listener;

    private final Plan plan = new Plan("pink", "hand", nCopies(8, nCopies(9, "첫 목표")), nCopies(64, false));

    @Test
    // 탈퇴 이벤트는 별도 트랜잭션에서 처리되므로 먼저 회원별 저장을 커밋한다.
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void 본인_기록만_조회하고_달성을_반영한_뒤_탈퇴하면_삭제한다() {
        try {
            var initial = command.save(5L, new SaveMandalart(null, plan));

            assertThat(query.find(5L)).contains(initial);
            assertThat(query.find(7L)).isEmpty();
            command.save(7L, new SaveMandalart(null, plan));
            var done = new ArrayList<>(plan.done());
            done.set(63, true);
            var changed = new Plan("blue", "sans", plan.goals(), done);
            var saved = command.save(5L, new SaveMandalart(initial.version(), changed));

            assertThat(saved.version()).isGreaterThan(initial.version());
            assertThat(query.find(5L).orElseThrow().plan()).isEqualTo(changed);
            listener.on(new MemberWithdrawnEvent(5L));
            listener.on(new MemberWithdrawnEvent(5L));
            assertThat(query.find(5L)).isEmpty();
            assertThat(query.find(7L).orElseThrow().plan()).isEqualTo(plan);
        } finally {
            listener.on(new MemberWithdrawnEvent(5L));
            listener.on(new MemberWithdrawnEvent(7L));
        }
    }

    @Test
    void 기존_기록을_새_초안으로_덮지_않는다() {
        command.save(5L, new SaveMandalart(null, plan));
        assertThatThrownBy(() -> command.save(5L, new SaveMandalart(null, plan)))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 이전_버전은_거절한다() {
        command.save(5L, new SaveMandalart(null, plan));
        assertThatThrownBy(() -> command.save(5L, new SaveMandalart(32L, plan))).isInstanceOf(GeneralException.class);
    }
}
