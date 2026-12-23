package com.donggree;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.curriculum.DepartmentView;
import com.donggree.curriculum.StudentTrack;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.graduation.NewStudent;
import com.donggree.graduation.PlannedGraduationService;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.roadmap.internal.application.RoadmapCommandService;
import com.donggree.roadmap.internal.application.RoadmapQueryService;
import com.donggree.roadmap.internal.application.exception.RoadmapErrorCode;
import com.donggree.roadmap.internal.domain.RoadmapPlan;
import com.donggree.roadmap.internal.domain.RoadmapRepository;
import com.donggree.roadmap.internal.presentation.RoadmapController;
import com.donggree.transcript.event.ReportDepartmentChangedEvent;
import com.donggree.user.UserLookupService;
import com.donggree.user.event.MemberWithdrawnEvent;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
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

    private static final Long TRACKED = 400L;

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

    @MockitoBean
    UserLookupService users;

    @MockitoBean
    CurriculumLookupService curriculum;

    @BeforeEach
    void setUp() {
        PlannedGraduationView empty = new PlannedGraduationView(0, 130, List.of(), List.of(), List.of(), false);
        given(graduation.evaluate(anyLong(), any())).willReturn(empty);
        given(graduation.evaluate(any(NewStudent.class), any())).willReturn(empty);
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

    @Test
    void 신입생은_학과를_먼저_고르고_다른_학과로_바꾸면_담은_과목이_모두_빠진다() {
        freshman(7L);
        assertError(() -> queries.getRoadmap(7L), RoadmapErrorCode.DEPARTMENT_REQUIRED);
        assertError(() -> commands.save(7L, plan("자료구조")), RoadmapErrorCode.DEPARTMENT_REQUIRED);
        assertError(() -> commands.changeDepartment(7L, 300L, null), RoadmapErrorCode.DEPARTMENT_NOT_AVAILABLE);

        assertThat(commands.changeDepartment(7L, 100L, null).freshman().departmentId())
                .isEqualTo(100L);
        commands.save(7L, plan("자료구조"));
        assertThat(commands.changeDepartment(7L, 100L, null).plan()).isEqualTo(plan("자료구조"));

        assertThat(commands.changeDepartment(7L, 200L, null).plan()).isEqualTo(RoadmapPlan.empty());
        assertThat(queries.getRoadmap(7L).plan()).isEqualTo(RoadmapPlan.empty());
        assertThat(queries.getRoadmap(7L).freshman().departmentId()).isEqualTo(200L);
    }

    @Test
    void 고른_학과의_졸업_요건이_없어지면_계획을_둔_채_학과를_다시_고르게_한다() {
        freshman(7L);
        commands.changeDepartment(7L, 100L, null);
        commands.save(7L, plan("자료구조"));

        given(curriculum.findDepartmentsWithRequirementSet(anyInt())).willReturn(List.of());
        assertError(() -> queries.getRoadmap(7L), RoadmapErrorCode.DEPARTMENT_REQUIRED);

        freshman(7L);
        assertThat(queries.getRoadmap(7L).plan()).isEqualTo(plan("자료구조"));
    }

    @Test
    void 과정을_나누는_학과는_과정까지_골라야_하고_과정을_바꾸면_계획을_비운다() {
        freshman(7L);
        assertError(() -> commands.changeDepartment(7L, TRACKED, null), RoadmapErrorCode.DEPARTMENT_NOT_AVAILABLE);
        assertError(
                () -> commands.changeDepartment(7L, 100L, StudentTrack.ADVANCED),
                RoadmapErrorCode.DEPARTMENT_NOT_AVAILABLE);

        assertThat(commands.changeDepartment(7L, TRACKED, StudentTrack.ADVANCED)
                        .freshman()
                        .track())
                .isEqualTo(StudentTrack.ADVANCED);
        commands.save(7L, plan("자료구조"));
        assertThat(commands.changeDepartment(7L, TRACKED, StudentTrack.ADVANCED).plan())
                .isEqualTo(plan("자료구조"));
        assertThat(commands.changeDepartment(7L, TRACKED, StudentTrack.GENERAL).plan())
                .isEqualTo(RoadmapPlan.empty());
    }

    @Test
    void 성적표의_과정이_신입생_때_고른_과정과_다르면_계획을_비운다() {
        freshman(7L);
        commands.changeDepartment(7L, TRACKED, StudentTrack.ADVANCED);
        commands.save(7L, plan("자료구조"));

        transactions.executeWithoutResult(
                status -> events.publishEvent(new ReportDepartmentChangedEvent(7L, TRACKED, StudentTrack.ADVANCED)));
        assertThat(roadmaps.findById(7L)).isPresent();

        transactions.executeWithoutResult(
                status -> events.publishEvent(new ReportDepartmentChangedEvent(7L, TRACKED, StudentTrack.GENERAL)));
        assertThat(roadmaps.findById(7L)).isEmpty();
    }

    @Test
    void 신입생이_아니면_로드맵에서_학과를_고를_수_없다() {
        assertError(() -> commands.changeDepartment(7L, 100L, null), RoadmapErrorCode.FRESHMAN_ONLY);
        assertError(() -> queries.getFreshmanDepartments(7L), RoadmapErrorCode.FRESHMAN_ONLY);
        assertThat(roadmaps.findById(7L)).isEmpty();
    }

    @Test
    void 학업_정보에서_학과를_바꾸면_커밋과_함께_그_회원의_로드맵만_비운다() {
        commands.save(7L, plan("자료구조"));
        commands.save(8L, plan("운영체제"));

        transactions.executeWithoutResult(
                status -> events.publishEvent(new ReportDepartmentChangedEvent(7L, 200L, StudentTrack.GENERAL)));

        assertThat(roadmaps.findById(7L)).isEmpty();
        assertThat(roadmaps.findById(8L)).isPresent();
    }

    @Test
    void 신입생이_고른_학과와_같은_성적표를_올리면_계획을_이어_쓰고_다르면_비운다() {
        freshman(7L);
        commands.changeDepartment(7L, 100L, null);
        commands.save(7L, plan("자료구조"));

        transactions.executeWithoutResult(
                status -> events.publishEvent(new ReportDepartmentChangedEvent(7L, 100L, StudentTrack.GENERAL)));
        assertThat(roadmaps.findById(7L).orElseThrow().getPlan()).isEqualTo(plan("자료구조"));

        transactions.executeWithoutResult(
                status -> events.publishEvent(new ReportDepartmentChangedEvent(7L, null, StudentTrack.GENERAL)));
        assertThat(roadmaps.findById(7L)).isEmpty();
    }

    private void freshman(Long memberId) {
        int year = LocalDate.now(ZoneId.of("Asia/Seoul")).getYear() + 1;
        given(users.findAdmissionYear(memberId)).willReturn(Optional.of(year));
        given(curriculum.findDepartmentsWithRequirementSet(year))
                .willReturn(List.of(
                        new DepartmentView(100L, "대학", "학과1"),
                        new DepartmentView(200L, "대학", "학과2"),
                        new DepartmentView(
                                TRACKED, "대학", "학과4", List.of(StudentTrack.ADVANCED, StudentTrack.GENERAL))));
    }

    private static void assertError(ThrowingCallable action, RoadmapErrorCode code) {
        assertThatThrownBy(action).isInstanceOfSatisfying(GeneralException.class, ex -> assertThat(ex.getCode())
                .isEqualTo(code));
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
