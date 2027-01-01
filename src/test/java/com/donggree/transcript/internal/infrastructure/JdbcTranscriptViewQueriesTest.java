package com.donggree.transcript.internal.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.transcript.internal.application.query.TranscriptLookupServiceImpl;
import com.donggree.transcript.internal.application.query.TranscriptViewMapper;
import com.donggree.transcript.internal.domain.enums.Grade;
import com.donggree.transcript.internal.domain.transcript.Transcript;
import com.donggree.transcript.internal.domain.transcript.TranscriptCreateData;
import com.donggree.transcript.internal.domain.transcript.TranscriptRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.NullSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class, JdbcTranscriptViewQueries.class})
class JdbcTranscriptViewQueriesTest {
    @Autowired
    private TranscriptRepository repository;

    @Autowired
    private JdbcTranscriptViewQueries queries;

    @Autowired
    private EntityManager em;

    private TranscriptLookupServiceImpl service() {
        return new TranscriptLookupServiceImpl(repository, new TranscriptViewMapper(new ObjectMapper()), queries);
    }

    @ParameterizedTest
    @EnumSource(StudentTrack.class)
    @NullSource
    void 원문을_제외해도_기존_판정_입력과_수강_순서를_유지한다(StudentTrack track) {
        Transcript old = repository.saveAndFlush(transcript(1L, "{}"));
        old.markAsDeleted(LocalDateTime.now());
        repository.flush();
        repository.saveAndFlush(transcript(2L, "{}"));
        Transcript t = transcript(
                1L,
                """
                {"rawText":"private-pdf","courses":["unused"],"meta":{"복수1":"학과","복수1졸업논문심사":"합격",
                "부전공2":"미등록","교직총학점":" 13 ","교직평점":"3.75"}}
                """);
        t.addCourseRecord("2023-1", "전공", "전공", "CSE1001", "자료구조", 3, Grade.A_PLUS, false);
        t.changeReportDepartment(200L, track);
        t.addCourseRecord("2023-2", "전선", null, "CSE2001", "운영체제", 3, Grade.A_ZERO, true);
        t.addCourseRecord("2024-1", "전필", null, "CSE2002", "데이터베이스", 1, Grade.F, false);
        t.addCourseRecord("2024-2", "전필", null, "CSE2003", "실습", 1, Grade.NP, false);
        t.addCourseRecord("2024-2", null, null, "CSE2004", "기타", 1, Grade.P, false);
        repository.saveAndFlush(t);
        em.clear();

        var actual = service().findByMemberId(1L).orElseThrow();
        assertThat(actual).isEqualTo(service().findById(t.getId()).orElseThrow());
        assertThat(actual.majorGpa()).isEqualByComparingTo("3.00");
        assertThat(actual.engineeringCertified()).isEqualTo(track == StudentTrack.ADVANCED);
        assertThat(actual.departmentId()).isEqualTo(200L);
        assertThat(actual.courseRecords().getFirst().courseTypeChosen()).isTrue();
        assertThat(actual.dualMajor1ThesisStatus()).isTrue();
        assertThat(actual.unresolvedAdditionalMajor()).isTrue();
        assertThat(actual.teachingCredits()).isEqualTo(13);
        assertThat(actual.teachingGpa()).isEqualByComparingTo("3.75");
        assertThat(queries.findByMemberId(1L).orElseThrow().header().metadata())
                .doesNotContain("rawText", "private-pdf", "courses", "unused");
        assertThat(repository.findById(t.getId()).orElseThrow().getRawData()).contains("private-pdf");
        assertThat(service().findByMemberId(3L)).isEmpty();
    }

    @Test
    void 과목과_메타가_없어도_성적표를_반환하고_삭제하면_제외한다() {
        Transcript t = repository.saveAndFlush(transcript(1L, "{}"));
        em.clear();
        var actual = service().findByMemberId(1L).orElseThrow();
        assertThat(actual).isEqualTo(service().findById(t.getId()).orElseThrow());
        assertThat(actual.courseRecords()).isEmpty();
        assertThat(actual.majorGpa()).isNull();
        repository.findById(t.getId()).orElseThrow().markAsDeleted(LocalDateTime.now());
        repository.flush();
        assertThat(service().findByMemberId(1L)).isEmpty();
    }

    private Transcript transcript(Long memberId, String raw) {
        return Transcript.create(new TranscriptCreateData(
                memberId,
                raw,
                2023,
                "재학",
                "단일",
                100L,
                null,
                null,
                300L,
                null,
                80,
                new BigDecimal("3.95"),
                4,
                "S1",
                true,
                false,
                false,
                false,
                true,
                null,
                false,
                2,
                false));
    }
}
