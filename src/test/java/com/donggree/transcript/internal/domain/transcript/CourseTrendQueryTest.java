package com.donggree.transcript.internal.domain.transcript;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.transcript.CourseTrendView;
import com.donggree.transcript.internal.application.query.CourseTrendLookupServiceImpl;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class, CourseTrendLookupServiceImpl.class})
class CourseTrendQueryTest {

    private static final long ME = 999L;
    private static final long DEPARTMENT = 100L;
    private static final long OTHER_DEPARTMENT = 200L;

    @Autowired
    private CourseTrendLookupServiceImpl service;

    @Autowired
    private EntityManager entityManager;

    private long nextId;

    @BeforeEach
    void setUp() {
        nextId = 1;
    }

    @Test
    void 같은_순서의_학기에_세_명_이상_들은_과목만_많이_들은_순으로_준다() {
        for (int i = 0; i < 4; i++) {
            long id = student(DEPARTMENT);
            take(id, "2024-1", "CSE1001", "전공");
            take(id, "2024-2", "CSE2001", "전공");
            if (i < 3) take(id, "2024-2", "CSE2002", "전공");
            if (i < 2) take(id, "2024-2", "CSE2003", "전공");
        }

        assertThat(department(1))
                .extracting(CourseTrendView::semesterNumber, CourseTrendView::courseCode)
                .containsExactly(tuple(1, "CSE1001"), tuple(2, "CSE2001"), tuple(2, "CSE2002"));
        assertThat(department(2)).extracting(CourseTrendView::semesterNumber).containsOnly(2);
    }

    @Test
    void 휴학과_계절학기를_건너뛰고_사람마다_몇_번째_정규학기인지로_센다() {
        long straight = student(DEPARTMENT);
        take(straight, "2024-1", "CSE1001", "전공");
        take(straight, "2024-2", "CSE2001", "전공");
        long leave = student(DEPARTMENT);
        take(leave, "2023-1", "CSE1001", "전공");
        take(leave, "2025-2", "CSE2001", "전공");
        long summer = student(DEPARTMENT);
        take(summer, "2024-1", "CSE1001", "전공");
        take(summer, "2024-여름", "LIB0001", "일교");
        take(summer, "2024-2", "CSE2001", "전공");

        assertThat(department(1))
                .extracting(CourseTrendView::semesterNumber, CourseTrendView::courseCode)
                .containsExactly(tuple(1, "CSE1001"), tuple(2, "CSE2001"));
    }

    @Test
    void 기간_전에_들은_과목은_빼되_학기_순서는_전체_기록으로_매긴다() {
        for (int i = 0; i < 3; i++) {
            long id = student(DEPARTMENT);
            take(id, "2022-2", "CSE1001", "전공");
            take(id, "2023-1", "CSE2001", "전공");
        }

        assertThat(department(1))
                .extracting(CourseTrendView::semesterNumber, CourseTrendView::courseCode)
                .containsExactly(tuple(2, "CSE2001"));
    }

    @Test
    void 탈퇴_회원의_익명_기록을_재학생_기록과_합쳐_센다() {
        take(student(DEPARTMENT), "2024-1", "CSE1001", "전공");
        take(student(DEPARTMENT), "2024-1", "CSE1001", "전공");
        assertThat(department(1)).isEmpty();

        anonymous(DEPARTMENT, "2024-1", "CSE1001");
        assertThat(department(1)).extracting(CourseTrendView::courseCode).containsExactly("CSE1001");
    }

    @Test
    void 본인_편입생_삭제된_성적표_재수강_복수전공_기록은_세지_않는다() {
        take(student(DEPARTMENT), "2024-1", "CSE1001", "전공");
        take(student(DEPARTMENT), "2024-1", "CSE1001", "전공");
        take(transcript(ME, DEPARTMENT, false, false), "2024-1", "CSE1001", "전공");
        take(transcript(501, DEPARTMENT, true, false), "2024-1", "CSE1001", "전공");
        take(transcript(502, DEPARTMENT, false, true), "2024-1", "CSE1001", "전공");
        take(student(OTHER_DEPARTMENT), "2024-1", "CSE1001", "전공");
        record(student(DEPARTMENT), "2024-1", "CSE1001", "전공", 3, true);
        take(student(DEPARTMENT), "2024-1", "CSE1001", "복수1");

        assertThat(department(1)).isEmpty();
    }

    @Test
    void 과목명은_가장_최근_이름을_쓰고_담을_수_없는_학점은_뺀다() {
        for (String semester : List.of("2023-1", "2024-1", "2025-1")) {
            long id = student(DEPARTMENT);
            entityManager
                    .createNativeQuery("INSERT INTO course_record(course_code, course_name, course_type_name, credits,"
                            + " grade, is_retake, semester, transcript_id)"
                            + " VALUES ('CSE1001', :name, '전공', 3, 'A0', false, :semester, :id)")
                    .setParameter("name", "과목 " + semester)
                    .setParameter("semester", semester)
                    .setParameter("id", id)
                    .executeUpdate();
            record(id, semester, "CSE0000", "전공", 0, false);
        }

        assertThat(department(1)).containsExactly(new CourseTrendView(1, "CSE1001", "과목 2025-1", "전공", 3));
    }

    private List<CourseTrendView> department(int from) {
        return service.findDepartmentTrends(ME, DEPARTMENT, 2023, from);
    }

    private static org.assertj.core.groups.Tuple tuple(Object... values) {
        return org.assertj.core.groups.Tuple.tuple(values);
    }

    private long student(long department) {
        return transcript(1000 + nextId, department, false, false);
    }

    private long transcript(long memberId, long department, boolean transfer, boolean deleted) {
        long id = nextId++;
        entityManager
                .createNativeQuery("INSERT INTO transcript(id, created_at, updated_at, deleted_at, academic_status,"
                        + " admission_year, completed_semesters, department_id, engineering_certified,"
                        + " english_course_target, global_talent_track, gpa, member_id, raw_data, selective_completion,"
                        + " thesis_status, total_credits, is_transfer) OVERRIDING SYSTEM VALUE"
                        + " VALUES (:id, now(), now(), CASE WHEN :deleted THEN now() END, '재학', 2023, 2, :department,"
                        + " false, false, false, 3.5, :memberId, '{}', false, false, 30, :transfer)")
                .setParameter("id", id)
                .setParameter("deleted", deleted)
                .setParameter("department", department)
                .setParameter("memberId", memberId)
                .setParameter("transfer", transfer)
                .executeUpdate();
        return id;
    }

    private void take(long transcriptId, String semester, String code, String type) {
        record(transcriptId, semester, code, type, 3, false);
    }

    private void record(long transcriptId, String semester, String code, String type, int credits, boolean retake) {
        entityManager
                .createNativeQuery("INSERT INTO course_record(course_code, course_name, course_type_name, credits,"
                        + " grade, is_retake, semester, transcript_id)"
                        + " VALUES (:code, :code, :type, :credits, 'A0', :retake, :semester, :id)")
                .setParameter("code", code)
                .setParameter("type", type)
                .setParameter("credits", credits)
                .setParameter("retake", retake)
                .setParameter("semester", semester)
                .setParameter("id", transcriptId)
                .executeUpdate();
    }

    private void anonymous(long department, String semester, String code) {
        entityManager
                .createNativeQuery("INSERT INTO anonymous_course_record(basket_id, department_id, admission_year,"
                        + " course_code, course_name, course_type_name, credits, semester, is_retake)"
                        + " VALUES (gen_random_uuid(), :department, 2023, :code, :code, '전공', 3, :semester, false)")
                .setParameter("department", department)
                .setParameter("code", code)
                .setParameter("semester", semester)
                .executeUpdate();
    }
}
