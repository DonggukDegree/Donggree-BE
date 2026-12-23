package com.donggree.transcript.internal.domain.transcript;

import static org.assertj.core.api.Assertions.assertThat;

import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.transcript.internal.domain.enums.Grade;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;

@DataJpaTest
@Import({JpaAuditingConfig.class, QueryDslConfig.class})
class TranscriptRepositoryTest {

    @Autowired
    private TranscriptRepository transcriptRepository;

    @Autowired
    private EntityManager entityManager;

    @Test
    void 탈퇴_정리는_다시_올려_숨겨진_이전_성적표와_수강_이력까지_지우고_다른_회원은_남긴다() {
        Transcript previous = saveTranscript(1L);
        previous.markAsDeleted(LocalDateTime.now());
        transcriptRepository.flush();
        saveTranscript(1L);
        saveTranscript(2L);
        entityManager.clear();

        int records = transcriptRepository.deleteAllCourseRecordsIncludingDeletedByMemberId(1L);
        int transcripts = transcriptRepository.deleteAllIncludingDeletedByMemberId(1L);

        assertThat(records).isEqualTo(2);
        assertThat(transcripts).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM transcript WHERE member_id = 1")).isZero();
        assertThat(count("SELECT count(*) FROM transcript WHERE member_id = 2")).isEqualTo(1);
        assertThat(count("SELECT count(*) FROM course_record")).isEqualTo(1);
    }

    @Test
    void 탈퇴_익명_복사는_가장_최근_성적표_수강_내역만_묶음_하나로_남기고_회원과_성적은_남기지_않는다() {
        Transcript previous = saveTranscript(1L);
        previous.markAsDeleted(LocalDateTime.now());
        transcriptRepository.flush();
        Transcript latest = saveTranscript(1L);
        latest.addCourseRecord("2023-2", "전공", "전공", "CSE2001", "알고리즘", 3, Grade.B_PLUS, true);
        transcriptRepository.saveAndFlush(latest);
        saveTranscript(2L);
        entityManager.clear();

        int copied = transcriptRepository.copyLatestCourseRecordsAnonymouslyByMemberId(1L);

        assertThat(copied).isEqualTo(2);
        assertThat(count("SELECT count(*) FROM anonymous_course_record")).isEqualTo(2);
        assertThat(count("SELECT count(DISTINCT basket_id) FROM anonymous_course_record"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM anonymous_course_record WHERE course_code = 'CSE2001'"
                        + " AND semester = '2023-2' AND is_retake AND admission_year = 2023 AND department_id = 100"))
                .isEqualTo(1);
        assertThat(
                        count(
                                "SELECT count(*) FROM information_schema.columns WHERE table_name = 'anonymous_course_record'"
                                        + " AND column_name IN ('member_id', 'transcript_id', 'grade', 'gpa', 'raw_data', 'created_at')"))
                .isZero();

        transcriptRepository.deleteAllCourseRecordsIncludingDeletedByMemberId(1L);
        transcriptRepository.deleteAllIncludingDeletedByMemberId(1L);

        assertThat(transcriptRepository.copyLatestCourseRecordsAnonymouslyByMemberId(1L))
                .isZero();
        assertThat(count("SELECT count(*) FROM anonymous_course_record")).isEqualTo(2);
    }

    @Test
    void 회원별_이수_학기_수는_삭제된_성적표를_빼고_요청한_회원만_돌려준다() {
        saveTranscript(1L).markAsDeleted(LocalDateTime.now());
        saveTranscript(2L);
        saveTranscript(3L);
        transcriptRepository.flush();
        entityManager.clear();

        assertThat(transcriptRepository.findCompletedSemestersByMemberIds(List.of(1L, 2L)))
                .containsExactly(new Object[] {2L, 4});
    }

    @Test
    void 학과를_바꾼_회원의_익명_복사는_원래_이수구분과_영역을_남긴다() {
        Transcript transcript = saveTranscript(1L);
        transcript.addCourseRecord("2023-2", "전공", "전문", "CSE2001", "알고리즘", 3, Grade.B_PLUS, false);
        transcript.addCourseRecord("2023-2", "전공", null, "CSE2002", "운영체제", 3, Grade.B_PLUS, false);
        transcript.changeReportDepartment(200L, null);
        transcriptRepository.saveAndFlush(transcript);

        transcriptRepository.copyLatestCourseRecordsAnonymouslyByMemberId(1L);

        assertThat(count("SELECT count(*) FROM course_record WHERE course_code IN ('CSE2001', 'CSE2002')"
                        + " AND course_type_name = '일교' AND area_name = '자선'"))
                .isEqualTo(2);
        assertThat(count("SELECT count(*) FROM anonymous_course_record WHERE course_type_name = '전공'"
                        + " AND (course_code = 'CSE2001' AND area_name = '전문'"
                        + " OR course_code = 'CSE2002' AND area_name IS NULL)"))
                .isEqualTo(2);
    }

    @Test
    void 학과를_바꿔도_과목은_저장한_순서로_읽는다() {
        Transcript transcript = saveTranscript(1L);
        transcript.addCourseRecord("2023-2", "전공", "전문", "CSE2001", "알고리즘", 3, Grade.B_PLUS, false);
        transcript.addCourseRecord("2023-2", "공교", null, "RGC0001", "교양", 3, Grade.B_PLUS, false);
        transcriptRepository.saveAndFlush(transcript);
        entityManager.clear();
        List<String> before = codes();

        transcriptRepository.findByMemberId(1L).orElseThrow().changeReportDepartment(200L, null);
        transcriptRepository.flush();
        entityManager.clear();

        assertThat(codes()).isEqualTo(before).endsWith("CSE2001", "RGC0001");
    }

    private List<String> codes() {
        return transcriptRepository.findByMemberId(1L).orElseThrow().getCourseRecords().stream()
                .map(CourseRecord::getCourseCode)
                .toList();
    }

    private long count(String sql) {
        return ((Number) entityManager.createNativeQuery(sql).getSingleResult()).longValue();
    }

    private Transcript saveTranscript(Long memberId) {
        Transcript transcript = Transcript.create(new TranscriptCreateData(
                memberId,
                "{\"pages\": []}",
                2023,
                "재학",
                "단일",
                100L,
                null,
                null,
                null,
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
                true,
                null,
                null,
                false));
        transcript.addCourseRecord("2023-1", "전공", "전공", "CSE1001", "자료구조", 3, Grade.A_PLUS, false);
        return transcriptRepository.saveAndFlush(transcript);
    }
}
