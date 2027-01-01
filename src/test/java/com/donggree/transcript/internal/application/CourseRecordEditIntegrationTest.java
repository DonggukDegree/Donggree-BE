package com.donggree.transcript.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.transcript.internal.application.command.CourseRecordUpdateCommand;
import com.donggree.transcript.internal.application.exception.TranscriptErrorCode;
import com.donggree.transcript.internal.application.pdf.TranscriptPdfReader;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.CourseRecord;
import com.donggree.transcript.internal.domain.transcript.CourseRecordData;
import com.donggree.transcript.internal.domain.transcript.CourseRecordEdit;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.donggree.user.UserIdentityService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@Import({JpaAuditingConfig.class, TranscriptCommandService.class})
class CourseRecordEditIntegrationTest {
    @Autowired
    TranscriptRepository repository;

    @Autowired
    TranscriptCommandService service;

    @Autowired
    EntityManager em;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    UserIdentityService identity;

    @MockitoBean
    TranscriptPdfReader reader;

    private Transcript seed(long member) {
        var t = Transcript.create(new TranscriptCreateData(
                member,
                "{}",
                2023,
                "재학",
                null,
                1L,
                null,
                null,
                null,
                null,
                9,
                new BigDecimal("3.00"),
                2,
                null,
                false,
                false,
                false,
                false,
                false,
                null,
                null,
                null,
                false));
        t.addCourseRecord("2024-1", "전공", "기초", "CSE1", "자료구조", 3, Grade.B_ZERO, false);
        t.addCourseRecord("2024-1", "전공", "기초", "CSE2", "운영체제", 3, Grade.B_ZERO, false);
        t.addCourseRecord("2024-2", "전공", "기초", "CSE1", "자료구조", 3, Grade.B_ZERO, true);
        return repository.saveAndFlush(t);
    }

    private static CourseRecordEdit edit(Long id, String code, String name, Grade grade) {
        return new CourseRecordEdit(id, new CourseRecordData("2024-1", "전공", "기초", code, name, 3, grade, false));
    }

    private String tuple(Long id) {
        return jdbc.queryForObject("select ctid::text from course_record where id=?", String.class, id);
    }

    @Test
    void 재수강만_삭제하고_원래_과목과_변경하지_않은_행은_유지한다() {
        var rows = seed(1).getCourseRecords();
        Long first = rows.get(0).getId(),
                second = rows.get(1).getId(),
                last = rows.get(2).getId();
        String originalTuple = tuple(second);
        em.clear();
        var result = service.updateCourseRecords(
                1L,
                new CourseRecordUpdateCommand(
                        List.of(
                                edit(first, "CSE3", "자료구조", Grade.F),
                                edit(second, "CSE2", "운영체제", Grade.B_ZERO),
                                edit(null, "CSE4", "네트워크", Grade.A_PLUS)),
                        List.of(last)));
        em.clear();
        var stored = repository.findByMemberId(1L).orElseThrow();
        var persisted = stored.getCourseRecords();
        assertThat(persisted).extracting(CourseRecord::getCourseCode).containsExactly("CSE3", "CSE2", "CSE4");
        assertThat(persisted.get(0).getId()).isEqualTo(first);
        assertThat(persisted.get(1).getId()).isEqualTo(second);
        assertThat(tuple(second)).isEqualTo(originalTuple);
        assertThat(persisted.getLast().getId()).isNotNull().isNotIn(first, second, last);
        assertThat(stored.getTotalCredits()).isEqualTo(6);
        assertThat(stored.getGpa()).isEqualByComparingTo("2.50");
        assertThat(result.semesterGroups().getFirst().records().getLast().id())
                .isEqualTo(persisted.getLast().getId());
    }

    @Test
    void 새_화면에서_기존_전부를_지우고_같은_번호의_새_과목만_추가할_수_있다() {
        var ids = seed(1).getCourseRecords().stream().map(CourseRecord::getId).toList();
        var result = service.updateCourseRecords(
                1L, new CourseRecordUpdateCommand(List.of(edit(null, "CSE1", "자료구조", Grade.A_ZERO)), ids));
        assertThat(result.semesterGroups().getFirst().records().getFirst().id()).isNotIn(ids);
    }

    @Test
    void 빈_삭제_목록으로_학수번호를_고친_후_원래_학과로_복귀한다() {
        var t = seed(1);
        t.changeReportDepartment(2L, null);
        repository.flush();
        var edits = t.getCourseRecords().stream()
                .map(r -> new CourseRecordEdit(
                        r.getId(),
                        new CourseRecordData(
                                r.getSemester(),
                                r.getCourseTypeName(),
                                r.getAreaName(),
                                "NEW1",
                                r.getCourseName(),
                                r.getCredits(),
                                r.getGrade(),
                                r.isRetake())))
                .toList();
        em.clear();
        service.updateCourseRecords(1L, new CourseRecordUpdateCommand(edits, List.of()));
        em.clear();
        var stored = repository.findByMemberId(1L).orElseThrow();
        stored.restoreDepartment();
        repository.flush();
        em.clear();
        assertThat(repository.findByMemberId(1L).orElseThrow().getCourseRecords())
                .allSatisfy(row -> {
                    assertThat(row.getCourseTypeName()).isEqualTo("전공");
                    assertThat(row.getAreaName()).isEqualTo("기초");
                    assertThat(row.getCourseCode()).isEqualTo("NEW1");
                });
    }

    @Test
    void 다른_학생의_번호와_삭제_누락_중복_및_구형과_신형이_섞인_요청을_거절한다() {
        var ids = seed(1).getCourseRecords().stream().map(CourseRecord::getId).toList();
        var other = seed(2).getCourseRecords().getFirst().getId();
        var keep = edit(ids.getFirst(), "CSE1", "자료구조", Grade.A_PLUS);
        var foreign = edit(other, "CSE1", "자료구조", Grade.A_PLUS);
        var deleted = ids.subList(1, 3);
        for (var cmd : List.of(
                new CourseRecordUpdateCommand(List.of(keep), null),
                new CourseRecordUpdateCommand(List.of(keep), List.of()),
                new CourseRecordUpdateCommand(List.of(keep, keep), deleted),
                new CourseRecordUpdateCommand(List.of(keep), ids),
                new CourseRecordUpdateCommand(List.of(foreign), deleted),
                new CourseRecordUpdateCommand(List.of(keep), List.of(other, ids.getLast())),
                new CourseRecordUpdateCommand(List.of(keep), List.of(ids.get(1), ids.get(1), ids.get(2))))) {
            assertThatThrownBy(() -> service.updateCourseRecords(1L, cmd))
                    .isInstanceOfSatisfying(GeneralException.class, e -> assertThat(e.getCode())
                            .isEqualTo(TranscriptErrorCode.INVALID_RECORD_SELECTION));
        }
        assertThat(repository.findByMemberId(1L).orElseThrow().getCourseRecords())
                .extracting(CourseRecord::getId)
                .containsExactlyElementsOf(ids);
    }
}
