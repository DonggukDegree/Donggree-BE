package com.donggree.transcript.internal.infrastructure;

import com.donggree.transcript.CourseRecordView;
import com.donggree.transcript.internal.application.query.TranscriptViewQueries;
import com.donggree.transcript.internal.application.readmodel.TranscriptSnapshot;
import com.donggree.transcript.internal.domain.enums.Grade;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class JdbcTranscriptViewQueries implements TranscriptViewQueries {
    private final JdbcTemplate jdbc;

    // 엔티티의 삭제 필터, 판정 기준 학과와 과정, 수강 기록 순서를 그대로 적용한다.
    private static final String SQL =
            """
            SELECT t.id, t.member_id, coalesce(t.report_department_id, t.department_id) AS department_id,
                   t.dual_major1_id, t.dual_major2_id, t.sub_major1_id, t.sub_major2_id,
                   t.admission_year, t.student_type,
                   CASE WHEN t.report_department_id IS NULL THEN t.engineering_certified
                        ELSE t.report_track IS NOT DISTINCT FROM 'ADVANCED' END AS engineering_certified,
                   t.total_credits, t.gpa, t.english_level, t.english_course_target,
                   t.completed_english_result, t.english_pass_result, t.thesis_status, t.is_transfer,
                   t.teaching_aptitude_count, jsonb_build_object('meta', t.raw_data -> 'meta')::text AS metadata,
                   c.id AS course_id, c.semester, c.course_code, c.course_type_name, c.area_name,
                   c.course_name, c.credits, c.grade, c.is_retake, c.original_course_type_name IS NOT NULL AS chosen
              FROM transcript t LEFT JOIN course_record c ON c.transcript_id = t.id
             WHERE t.member_id = ? AND t.deleted_at IS NULL
             ORDER BY c.id
            """;

    @Override
    public Optional<TranscriptSnapshot> findByMemberId(Long memberId) {
        return jdbc.query(
                SQL,
                rs -> {
                    if (!rs.next()) return Optional.empty();
                    long id = rs.getLong("id");
                    var courses = new ArrayList<CourseRecordView>();
                    // 성적표 정보는 첫 행에서 한 번만 읽고 수강 기록만 누적한다.
                    var header = header(rs);
                    do {
                        if (rs.getLong("id") != id) throw new IncorrectResultSizeDataAccessException(1);
                        if (rs.getObject("course_id") != null) courses.add(course(rs));
                    } while (rs.next());
                    return Optional.of(new TranscriptSnapshot(header, courses));
                },
                memberId);
    }

    private static TranscriptSnapshot.Header header(ResultSet rs) throws SQLException {
        return new TranscriptSnapshot.Header(
                rs.getLong("id"),
                rs.getLong("member_id"),
                rs.getObject("department_id", Long.class),
                rs.getObject("dual_major1_id", Long.class),
                rs.getObject("dual_major2_id", Long.class),
                rs.getObject("sub_major1_id", Long.class),
                rs.getObject("sub_major2_id", Long.class),
                rs.getInt("admission_year"),
                rs.getString("student_type"),
                rs.getBoolean("engineering_certified"),
                rs.getInt("total_credits"),
                rs.getBigDecimal("gpa"),
                rs.getString("english_level"),
                rs.getBoolean("english_course_target"),
                rs.getObject("completed_english_result", Boolean.class),
                rs.getObject("english_pass_result", Boolean.class),
                rs.getBoolean("thesis_status"),
                rs.getBoolean("is_transfer"),
                rs.getObject("teaching_aptitude_count", Integer.class),
                rs.getString("metadata"));
    }

    private static CourseRecordView course(ResultSet rs) throws SQLException {
        Grade grade = Grade.fromValue(rs.getString("grade"));
        return new CourseRecordView(
                rs.getString("semester"),
                rs.getString("course_code"),
                rs.getString("course_type_name"),
                rs.getString("area_name"),
                rs.getString("course_name"),
                rs.getInt("credits"),
                grade != Grade.F && grade != Grade.NP,
                rs.getBoolean("is_retake"),
                grade.getValue(),
                rs.getBoolean("chosen"));
    }
}
