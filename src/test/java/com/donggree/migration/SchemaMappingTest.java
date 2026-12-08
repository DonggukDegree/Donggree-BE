package com.donggree.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManagerFactory;
import java.sql.SQLException;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.domain.EntityScan;
import org.springframework.boot.autoconfigure.flyway.FlywayAutoConfiguration;
import org.springframework.boot.autoconfigure.jdbc.DataSourceAutoConfiguration;
import org.springframework.boot.autoconfigure.orm.jpa.HibernateJpaAutoConfiguration;
import org.springframework.boot.autoconfigure.transaction.TransactionAutoConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SchemaMappingTest extends MigrationDatabase {
    @Test
    void Flyway_적용_직후_전체_엔티티와_이벤트_매핑을_validate한다() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        DataSourceAutoConfiguration.class,
                        FlywayAutoConfiguration.class,
                        HibernateJpaAutoConfiguration.class,
                        TransactionAutoConfiguration.class))
                .withUserConfiguration(Mappings.class)
                .withPropertyValues(
                        "spring.datasource.url=" + databaseUrl,
                        "spring.datasource.username=" + user,
                        "spring.datasource.password=" + password,
                        "spring.datasource.driver-class-name=org.postgresql.Driver",
                        "spring.flyway.enabled=true",
                        "spring.flyway.baseline-on-migrate=false",
                        "spring.flyway.clean-disabled=true",
                        "spring.jpa.hibernate.ddl-auto=validate",
                        "spring.flyway.locations=classpath:db/migration")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(EntityManagerFactory.class).isOpen())
                            .isTrue();
                    assertThat(context.getBean(Flyway.class)
                                    .info()
                                    .current()
                                    .getVersion()
                                    .getVersion())
                            .isEqualTo("22");
                });
    }

    @Test
    void V14_2는_ADMIN을_SUPER_ADMIN으로_바꾸고_학번_있는_회원만_온보딩_완료로_채운다() throws Exception {
        Flyway.configure()
                .configuration(flyway().getConfiguration())
                .target("14.1")
                .load()
                .migrate();
        execute(
                """
                INSERT INTO public.member (created_at, updated_at, email, identity_verified, oauth_id, role, student_id)
                VALUES ('2026-03-02 09:00', now(), 'admin@example.invalid', false, 'migration-admin', 'ADMIN', '2020000001'),
                       ('2026-03-03 09:00', now(), 'student@example.invalid', true, 'migration-student', 'STUDENT', '2023000001'),
                       ('2026-03-04 09:00', now(), 'new@example.invalid', false, 'migration-new', 'STUDENT', NULL);
                """);

        flyway().migrate();

        assertThat(scalar("SELECT role FROM public.member WHERE oauth_id = 'migration-admin'"))
                .isEqualTo("SUPER_ADMIN");
        assertThat(scalar("SELECT count(*) FROM public.member WHERE role = 'ADMIN'"))
                .isEqualTo("0");
        assertThat(scalar("SELECT onboarded_at FROM public.member WHERE oauth_id = 'migration-admin'"))
                .startsWith("2026-03-02 09:00");
        assertThat(scalar("SELECT onboarded_at FROM public.member WHERE oauth_id = 'migration-student'"))
                .startsWith("2026-03-03 09:00");
        assertThat(scalar("SELECT onboarded_at FROM public.member WHERE oauth_id = 'migration-new'"))
                .isNull();
        assertThat(scalar("SELECT count(*) FROM public.member WHERE staff_approved_at IS NOT NULL"))
                .isEqualTo("0");
        execute(
                """
                INSERT INTO public.member (created_at, updated_at, email, identity_verified, oauth_id, role)
                VALUES (now(), now(), 'staff@example.invalid', false, 'migration-staff', 'STAFF'),
                       (now(), now(), 'external@example.invalid', false, 'migration-external', 'EXTERNAL');
                """);
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.member (created_at, updated_at, email, identity_verified, oauth_id, role)
                VALUES (now(), now(), 'legacy@example.invalid', false, 'migration-legacy', 'ADMIN')
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23514");
    }

    @Test
    void 운영_V14_2_이후_동아리_마이그레이션은_울타리치기_적립을_유지한다() throws Exception {
        Flyway.configure()
                .configuration(flyway().getConfiguration())
                .target("14.2")
                .load()
                .migrate();
        execute(
                """
                INSERT INTO public.point_history (member_id, reason, amount, target_id, created_at)
                VALUES (1, 'FENCE_SOLVED', 10, 20261202, now());
                """);

        flyway().migrate();

        assertThat(scalar("SELECT count(*) FROM public.point_history WHERE reason = 'FENCE_SOLVED'"))
                .isEqualTo("1");
        execute(
                """
                INSERT INTO public.point_history (member_id, reason, amount, target_id, created_at)
                VALUES (2, 'FENCE_SOLVED', 10, 20261203, now()), (2, 'CLUB_FIRST_REGISTRATION', 500, 7, now());
                """);
    }

    @Test
    void V21은_탈퇴_회원의_최근_수강_내역만_익명_기록으로_옮기고_성적표를_지운다() throws Exception {
        Flyway.configure()
                .configuration(flyway().getConfiguration())
                .target("20")
                .load()
                .migrate();
        execute(
                """
                INSERT INTO public.member (id, created_at, updated_at, email, identity_verified, oauth_id, role, deleted_at)
                VALUES (901, now(), now(), 'gone@example.invalid', false, 'migration-gone', 'STUDENT', now()),
                       (902, now(), now(), 'stay@example.invalid', false, 'migration-stay', 'STUDENT', NULL);
                INSERT INTO public.transcript (id, created_at, updated_at, academic_status, admission_year,
                    completed_semesters, engineering_certified, english_course_target, global_talent_track,
                    gpa, member_id, raw_data, selective_completion, thesis_status, total_credits, is_transfer,
                    department_id, deleted_at)
                VALUES (801, now(), now(), '재학', 2022, 0, false, false, false, 3.1, 901, '{}', false, false, 0, false, 7, now()),
                       (802, now(), now(), '재학', 2022, 0, false, false, false, 3.2, 901, '{}', false, false, 0, false, 7, NULL),
                       (803, now(), now(), '재학', 2024, 0, false, false, false, 4.0, 902, '{}', false, false, 0, false, 8, NULL);
                INSERT INTO public.course_record (transcript_id, course_code, course_name, credits, grade, is_retake, semester)
                VALUES (801, 'OLD0001', '이전 과목', 3, 'A+', false, '2022-1'),
                       (802, 'NEW0001', '최근 과목 1', 3, 'B+', false, '2022-1'),
                       (802, 'NEW0002', '최근 과목 2', 2, 'A0', true, '2022-2'),
                       (803, 'STAY001', '재학 과목', 3, 'A+', false, '2024-1');
                """);

        flyway().migrate();

        assertThat(scalar("SELECT count(*) FROM public.anonymous_course_record"))
                .isEqualTo("2");
        assertThat(scalar("SELECT count(DISTINCT basket_id) FROM public.anonymous_course_record"))
                .isEqualTo("1");
        assertThat(scalar(
                        "SELECT string_agg(course_code, ',' ORDER BY course_code) FROM public.anonymous_course_record"))
                .isEqualTo("NEW0001,NEW0002");
        assertThat(
                        scalar(
                                "SELECT count(*) FROM public.anonymous_course_record WHERE department_id = 7 AND admission_year = 2022"))
                .isEqualTo("2");
        assertThat(scalar("SELECT count(*) FROM public.transcript WHERE member_id = 901"))
                .isEqualTo("0");
        assertThat(scalar("SELECT count(*) FROM public.course_record")).isEqualTo("1");
        assertThat(scalar("SELECT count(*) FROM public.transcript WHERE member_id = 902"))
                .isEqualTo("1");
    }

    @Test
    void 운영의_동명_학과와_설정별_규칙_및_역할_정규화_제약을_보존한다() throws Exception {
        flyway().migrate();
        execute(
                """
                INSERT INTO public.college (college_name) VALUES ('migration-college-a'), ('migration-college-b');
                INSERT INTO public.department (college_id, department_name) VALUES (1, 'migration-department'), (2, 'migration-department');
                INSERT INTO public.rule_type (type_name, course_type) VALUES ('MIN_CREDITS', 'FIRST_MAJOR');
                INSERT INTO public.graduation_rule (rule_type_id, rule_name, rule_config) VALUES
                    (1, 'migration-rule', '{"minCredits":12,"applicableMajorRoles":["SINGLE_PRIMARY"]}'),
                    (1, 'migration-rule', '{"minCredits":24,"applicableMajorRoles":["SINGLE_PRIMARY"]}');
                """);
        assertThat(scalar("SELECT count(*) FROM public.department")).isEqualTo("2");
        assertThat(scalar("SELECT count(*) FROM public.graduation_rule")).isEqualTo("2");
        assertThatThrownBy(
                        () -> execute(
                                "INSERT INTO public.department (college_id, department_name) VALUES (1, 'migration-department')"))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23505");
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.graduation_rule (rule_type_id, rule_name, rule_config)
                VALUES (1, 'non-canonical', '{"minCredits":12,"applicableMajorRoles":["SINGLE_PRIMARY","SECONDARY","SINGLE_PRIMARY"]}')
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23514");
        assertThat(
                        scalar(
                                """
                SELECT public.normalize_graduation_rule_roles(
                  '{"applicableMajorRoles":["SINGLE_PRIMARY","SECONDARY","SINGLE_PRIMARY"]}'::jsonb)::text
                """))
                .isEqualTo("{\"applicableMajorRoles\": [\"SECONDARY\", \"SINGLE_PRIMARY\"]}");
    }

    @Test
    void 장소_신고는_회원당_장소별_처리_대기_1건과_기타_설명_필수를_DB에서도_지킨다() throws Exception {
        flyway().migrate();
        execute(
                """
                INSERT INTO public.place (name, category, sub_category, latitude, longitude, status, version,
                    created_by, info_updated_at, created_at, updated_at)
                    VALUES ('migration-place', 'ETC', 'ETC', 37.558, 127.0, 'VISIBLE', 0, 1, now(), now(), now());
                INSERT INTO public.place_report (place_id, reporter_id, reason, status, created_at, updated_at)
                    VALUES (1, 7, 'CLOSED', 'PENDING', now(), now());
                """);
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.place_report (place_id, reporter_id, reason, status, created_at, updated_at)
                    VALUES (1, 7, 'WRONG_NAME', 'PENDING', now(), now())
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23505");
        execute(
                """
                UPDATE public.place_report SET status = 'RESOLVED', processed_at = now();
                INSERT INTO public.place_report (place_id, reporter_id, reason, status, created_at, updated_at)
                    VALUES (1, 7, 'WRONG_NAME', 'PENDING', now(), now());
                """);
        assertThat(scalar("SELECT count(*) FROM public.place_report")).isEqualTo("2");
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.place_report (place_id, reporter_id, reason, status, created_at, updated_at)
                    VALUES (1, 8, 'OTHER', 'PENDING', now(), now())
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23514");
    }

    @Test
    void 리뷰는_회원당_장소별_미삭제_1건과_별점_본문_제약을_DB에서도_지킨다() throws Exception {
        flyway().migrate();
        execute(
                """
                INSERT INTO public.place (name, category, sub_category, latitude, longitude, status, version,
                    created_by, info_updated_at, created_at, updated_at)
                    VALUES ('migration-place', 'ETC', 'ETC', 37.558, 127.0, 'VISIBLE', 0, 1, now(), now(), now());
                INSERT INTO public.place_review (place_id, author_id, rating, content, status, created_at, updated_at)
                    VALUES (1, 7, 5, 'migration-review-content', 'VISIBLE', now(), now());
                """);
        String duplicate =
                """
                INSERT INTO public.place_review (place_id, author_id, rating, content, status, created_at, updated_at)
                    VALUES (1, 7, 4, 'migration-review-again', 'VISIBLE', now(), now())
                """;
        assertThatThrownBy(() -> execute(duplicate))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23505");
        execute("UPDATE public.place_review SET deleted_at = now()");
        execute(duplicate);
        assertThat(scalar("SELECT count(*) FROM public.place_review")).isEqualTo("2");
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.place_review (place_id, author_id, rating, content, status, created_at, updated_at)
                    VALUES (1, 8, 6, 'migration-review-content', 'VISIBLE', now(), now())
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23514");
        execute(
                """
                INSERT INTO public.place_review_report (review_id, reporter_id, reason, status, created_at, updated_at)
                    SELECT max(id), 8, 'ABUSE', 'PENDING', now(), now() FROM public.place_review;
                """);
        assertThatThrownBy(
                        () -> execute(
                                """
                INSERT INTO public.place_review_report (review_id, reporter_id, reason, status, created_at, updated_at)
                    SELECT max(id), 8, 'SPAM', 'PENDING', now(), now() FROM public.place_review
                """))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23505");
    }

    @Test
    void V7은_없앤_상세카테고리를_기타로_옮기고_태그는_정의된_값만_받는다() throws Exception {
        var beforeV7 = org.flywaydb.core.Flyway.configure()
                .configuration(flyway().getConfiguration())
                .target("6")
                .load();
        beforeV7.migrate();
        execute(
                """
                INSERT INTO public.place (name, category, sub_category, latitude, longitude, status, version,
                    created_by, info_updated_at, created_at, updated_at)
                    VALUES ('migration-pocha', 'BAR', 'POCHA', 37.558, 127.0, 'VISIBLE', 0, 1, now(), now(), now()),
                           ('migration-study', 'STUDY', 'STUDY_FRIENDLY_CAFE', 37.558, 127.0, 'VISIBLE', 0, 1, now(), now(), now());
                """);
        flyway().migrate();

        assertThat(scalar("SELECT string_agg(sub_category, ',' ORDER BY id) FROM public.place"))
                .isEqualTo("BAR_ETC,STUDY_ETC");
        execute("INSERT INTO public.place_tag (place_id, tag) VALUES (1, 'SOLO_DINING'), (1, 'SHORTCUT')");
        assertThatThrownBy(() -> execute("INSERT INTO public.place_tag (place_id, tag) VALUES (1, 'UNKNOWN')"))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("23514");
    }

    @Test
    void V12는_장소_설명과_수정_이력_설명을_500자까지_담는다() throws Exception {
        flyway().migrate();
        execute(
                """
                INSERT INTO public.place (name, category, sub_category, latitude, longitude, description, status, version,
                    created_by, info_updated_at, created_at, updated_at)
                    VALUES ('migration-place', 'ETC', 'SMOKING_AREA', 37.558, 127.0, repeat('가', 500), 'VISIBLE', 0, 1,
                    now(), now(), now());
                """);
        assertThat(scalar("SELECT length(description) FROM public.place")).isEqualTo("500");
        assertThat(
                        scalar(
                                """
                SELECT string_agg(character_maximum_length::text, ',' ORDER BY column_name)
                FROM information_schema.columns
                WHERE table_schema = 'public' AND table_name = 'place_edit_history'
                    AND column_name IN ('before_description', 'after_description')
                """))
                .isEqualTo("500,500");
        assertThatThrownBy(() -> execute("UPDATE public.place SET description = repeat('가', 501)"))
                .isInstanceOf(SQLException.class)
                .extracting(e -> ((SQLException) e).getSQLState())
                .isEqualTo("22001");
    }

    // 실제 Modulith 자동 설정과 같은 기본 이벤트 엔티티만 포함한다. archive 모드는 사용하지 않는다.
    @TestConfiguration(proxyBeanMethods = false)
    @EntityScan(basePackages = {"com.donggree", "org.springframework.modulith.events.jpa.updating"})
    static class Mappings {}
}
