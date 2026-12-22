package com.donggree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.roadmap.internal.application.RoadmapCommandService;
import com.donggree.roadmap.internal.application.RoadmapQueryService;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.roadmap.internal.presentation.RoadmapController;
import com.donggree.user.event.MemberWithdrawnEvent;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

/** 실제 PostgreSQL에서 로드맵의 저장·교체·회원별 분리와 탈퇴 시 삭제를 검증한다. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = "spring.jpa.show-sql=false")
class RoadmapIntegrationTest {

    @Autowired
    RoadmapCommandService commands;

    @Autowired
    RoadmapQueryService queries;

    @Autowired
    RoadmapRepository roadmaps;

    @Autowired
    ApplicationEventPublisher events;

    @Autowired
    ApplicationContext context;

    @Autowired
    TransactionTemplate transactions;

    @MockitoBean
    PlannedGraduationService graduation;

    @BeforeEach
    void setUp() {
        given(graduation.evaluate(anyLong(), any()))
                .willReturn(new PlannedGraduationView(0, 130, List.of(), List.of(), List.of(), false));
    }

    @AfterEach
    void clean() {
        roadmaps.deleteAll();
    }

    @Test
    void 저장한_계획을_회원별로_그대로_돌려주고_다시_저장하면_교체한다() {
        commands.save(7L, plan("자료구조"));
        commands.save(8L, plan("운영체제"));

        assertThat(queries.getRoadmap(7L).plan()).isEqualTo(plan("자료구조"));

        commands.save(7L, plan("알고리즘"));
        assertThat(queries.getRoadmap(7L).plan()).isEqualTo(plan("알고리즘"));
        assertThat(queries.getRoadmap(8L).plan()).isEqualTo(plan("운영체제"));
        assertThat(queries.getRoadmap(9L).plan()).isEqualTo(RoadmapPlan.empty());
    }

    @Test
    void 요건_키가_잘못되면_저장하지_않는다() {
        RoadmapPlan invalid = new RoadmapPlan(
                List.of(new RoadmapPlan.Semester("2027-1", null, null, false)),
                List.of(new RoadmapPlan.Course("a", "wrong", "2027-1", "", "", "", 3, false)),
                List.of());

        assertThatThrownBy(() -> commands.save(7L, invalid)).isInstanceOf(GeneralException.class);
        assertThat(roadmaps.findById(7L)).isEmpty();
    }

    @Test
    void 출시_전에는_기본_설정에서_API를_열지_않는다() {
        assertThat(context.getBeansOfType(RoadmapController.class)).isEmpty();
    }

    @Test
    void 탈퇴하면_그_회원의_로드맵만_지운다() {
        commands.save(7L, plan("자료구조"));
        commands.save(8L, plan("운영체제"));

        transactions.executeWithoutResult(status -> events.publishEvent(new MemberWithdrawnEvent(7L)));

        await().atMost(Duration.ofSeconds(10)).until(() -> roadmaps.findById(7L).isEmpty());
        assertThat(roadmaps.findById(8L)).isPresent();
    }

    private static RoadmapPlan plan(String name) {
        return new RoadmapPlan(
                List.of(
                        new RoadmapPlan.Semester("2027-1", 18, 1, false),
                        new RoadmapPlan.Semester("2027-하", null, null, true)),
                List.of(new RoadmapPlan.Course("a", "free:FIRST_MAJOR", "2027-1", name, "CSE2017", "이산수학", 3, true)),
                List.of("rule:5"));
    }
}
