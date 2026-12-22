package com.donggree.transcript.internal.domain.transcript;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TranscriptRepository extends JpaRepository<Transcript, Long> {

    Optional<Transcript> findByMemberId(Long memberId);

    /**
     * 탈퇴 회원의 가장 최근 성적표(id가 가장 큰 것, 소프트 삭제 여부 무관) 수강 내역을 개인을 알 수 없는 익명 수강 기록으로 복사한다.
     * 회원·성적·시각 정보 없이 학과·입학년도·과목·이수 학기만 남기고, 한 사람의 묶음은 무작위 basket_id 하나를 쓴다.
     * 원본 삭제 전에 같은 트랜잭션에서 호출한다. 남은 성적표가 없으면 아무것도 넣지 않는다.
     */
    @Modifying(flushAutomatically = true)
    @Query(
            value =
                    "WITH latest AS MATERIALIZED (SELECT id, department_id, admission_year, gen_random_uuid() AS basket_id"
                            + " FROM transcript WHERE member_id = :memberId ORDER BY id DESC LIMIT 1)"
                            + " INSERT INTO anonymous_course_record (basket_id, department_id, admission_year, course_code,"
                            + " course_name, course_type_name, area_name, credits, semester, is_retake)"
                            + " SELECT l.basket_id, l.department_id, l.admission_year, c.course_code, c.course_name,"
                            + " c.course_type_name, c.area_name, c.credits, c.semester, c.is_retake"
                            + " FROM latest l JOIN course_record c ON c.transcript_id = l.id",
            nativeQuery = true)
    int copyLatestCourseRecordsAnonymouslyByMemberId(@Param("memberId") Long memberId);

    /**
     * 회원의 수강 이력을 다시 올려 숨겨진(소프트 삭제된) 이전 성적표 것까지 모두 물리 삭제한다.
     * 삭제 제외 조건(@SQLRestriction)을 우회하려고 네이티브 쿼리를 쓴다. 성적표 삭제 전에 호출한다.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "DELETE FROM course_record WHERE transcript_id IN"
                    + " (SELECT id FROM transcript WHERE member_id = :memberId)",
            nativeQuery = true)
    int deleteAllCourseRecordsIncludingDeletedByMemberId(@Param("memberId") Long memberId);

    /** 회원의 성적표를 소프트 삭제된 이전 성적표까지 모두 물리 삭제한다. 수강 이력을 먼저 지운 뒤 호출한다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(value = "DELETE FROM transcript WHERE member_id = :memberId", nativeQuery = true)
    int deleteAllIncludingDeletedByMemberId(@Param("memberId") Long memberId);

    /**
     * 같은 순서의 학기에 최소 인원 이상이 들은 과목을 학기 순서, 많이 들은 순으로 찾는다.
     * 사람마다 과목을 들은 정규학기에 차례로 번호를 매기므로 휴학은 건너뛴다. 재수강은 처음 들은 시기가 아니어서 세지 않는다.
     * 편입생은 첫 학기가 1학년이 아니어서 뺀다. 탈퇴 회원의 익명 기록에는 편입 여부가 없어 그대로 센다.
     *
     * @param sinceSemester 이 학기부터 들은 기록만 센다. 학기 순서는 그 전 기록까지 포함해 매긴다.
     */
    @Query(
            value =
                    """
                    WITH history AS (
                        SELECT 'm' || t.id AS person, c.semester, c.course_code, c.course_name, c.course_type_name,
                               c.credits, c.is_retake
                        FROM transcript t JOIN course_record c ON c.transcript_id = t.id
                        WHERE t.deleted_at IS NULL AND NOT t.is_transfer AND t.member_id <> :memberId
                          AND t.department_id = :departmentId
                        UNION ALL
                        SELECT 'a' || a.basket_id, a.semester, a.course_code, a.course_name, a.course_type_name,
                               a.credits, a.is_retake
                        FROM anonymous_course_record a
                        WHERE a.department_id = :departmentId
                    ), numbered AS (
                        SELECT h.*, DENSE_RANK() OVER (PARTITION BY h.person ORDER BY h.semester) AS semester_number
                        FROM history h
                        WHERE h.semester ~ '^[0-9]{4}-[12]$'
                    )
                    SELECT CAST(n.semester_number AS integer) AS "semesterNumber",
                           n.course_code AS "courseCode",
                           (ARRAY_AGG(n.course_name ORDER BY n.semester DESC, n.course_name))[1] AS "courseName",
                           MODE() WITHIN GROUP (ORDER BY n.course_type_name) AS "courseTypeName",
                           MODE() WITHIN GROUP (ORDER BY n.credits) AS "credits"
                    FROM numbered n
                    WHERE n.semester >= :sinceSemester AND n.semester_number >= :fromSemesterNumber
                      AND NOT n.is_retake AND n.course_type_name IN (:courseTypes)
                      AND n.course_code IS NOT NULL AND n.course_name IS NOT NULL AND n.credits BETWEEN 1 AND 4
                    GROUP BY n.semester_number, n.course_code
                    HAVING COUNT(DISTINCT n.person) >= :minStudents
                    ORDER BY n.semester_number, COUNT(DISTINCT n.person) DESC, n.course_code
                    """,
            nativeQuery = true)
    java.util.List<CourseTrendRow> findCourseTrends(
            @Param("memberId") Long memberId,
            @Param("departmentId") Long departmentId,
            @Param("courseTypes") java.util.Collection<String> courseTypes,
            @Param("sinceSemester") String sinceSemester,
            @Param("fromSemesterNumber") int fromSemesterNumber,
            @Param("minStudents") int minStudents);

    /** 회원별 주전공 학과 ID만 읽는다(삭제된 성적표·학과 미연결 제외). */
    @Query("select t.memberId, t.departmentId from Transcript t"
            + " where t.memberId in :memberIds and t.departmentId is not null")
    java.util.List<Object[]> findDepartmentIdsByMemberIds(@Param("memberIds") java.util.Collection<Long> memberIds);

    @Query("SELECT t.completedSemesters FROM Transcript t WHERE t.memberId = :memberId")
    Optional<Integer> findCompletedSemestersByMemberId(@Param("memberId") Long memberId);

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.id = :id")
    Optional<Transcript> findWithCourseRecordsById(@Param("id") Long id);

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.memberId = :memberId")
    Optional<Transcript> findWithCourseRecordsByMemberId(@Param("memberId") Long memberId);
}
