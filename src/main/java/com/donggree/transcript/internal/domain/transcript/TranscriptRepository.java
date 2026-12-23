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
     * 졸업 요건 기준 학과를 바꾼 회원도 성적표의 원래 학과와 이수구분, 이수영역을 남긴다. 원본 삭제 전에 같은 트랜잭션에서 호출한다. 남은 성적표가 없으면 아무것도 넣지 않는다.
     */
    @Modifying(flushAutomatically = true)
    @Query(
            value =
                    "WITH latest AS MATERIALIZED (SELECT id, department_id, admission_year, gen_random_uuid() AS basket_id"
                            + " FROM transcript WHERE member_id = :memberId ORDER BY id DESC LIMIT 1)"
                            + " INSERT INTO anonymous_course_record (basket_id, department_id, admission_year, course_code,"
                            + " course_name, course_type_name, area_name, credits, semester, is_retake)"
                            + " SELECT l.basket_id, l.department_id, l.admission_year, c.course_code, c.course_name,"
                            + " COALESCE(c.original_course_type_name, c.course_type_name),"
                            + " CASE WHEN c.original_course_type_name IS NULL THEN c.area_name ELSE c.original_area_name END,"
                            + " c.credits, c.semester,"
                            + " c.is_retake"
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
     * 졸업 요건 기준 학과를 바꾼 회원은 성적표의 원래 학과와 이수구분으로 센다.
     * 학수번호가 달라도 과목명이 같으면 한 과목으로 센다. 번호와 이름은 요청한 학과에서 최근에 쓴 것을 먼저 고른다.
     *
     * @param departmentIds 요청한 학과와 함께 셀 학과(요청한 학과 포함)
     * @param sinceSemester 이 학기부터 들은 기록만 센다. 학기 순서는 그 전 기록까지 포함해 매긴다.
     */
    @Query(
            value =
                    """
                    WITH history AS (
                        SELECT 'm' || t.id AS person, t.department_id, c.semester, c.course_code, c.course_name,
                               COALESCE(c.original_course_type_name, c.course_type_name) AS course_type_name,
                               c.credits, c.is_retake
                        FROM transcript t JOIN course_record c ON c.transcript_id = t.id
                        WHERE t.deleted_at IS NULL AND NOT t.is_transfer AND t.member_id <> :memberId
                          AND t.department_id IN (:departmentIds)
                        UNION ALL
                        SELECT 'a' || a.basket_id, a.department_id, a.semester, a.course_code, a.course_name, a.course_type_name,
                               a.credits, a.is_retake
                        FROM anonymous_course_record a
                        WHERE a.department_id IN (:departmentIds)
                    ), numbered AS (
                        SELECT h.*, DENSE_RANK() OVER (PARTITION BY h.person ORDER BY h.semester) AS semester_number
                        FROM history h
                        WHERE h.semester ~ '^[0-9]{4}-[12]$'
                    ), counted AS (
                        SELECT n.* FROM numbered n
                        WHERE n.semester >= :sinceSemester AND n.semester_number >= :fromSemesterNumber
                          AND NOT n.is_retake AND n.course_type_name IN (:courseTypes)
                          AND n.course_code IS NOT NULL AND n.course_name IS NOT NULL AND n.credits BETWEEN 1 AND 4
                    ), titles AS (
                        SELECT DISTINCT ON (c.course_code) c.course_code,
                               regexp_replace(replace(c.course_name, '<영어>', ''), '\\s', '', 'g') AS title
                        FROM counted c
                        ORDER BY c.course_code, c.semester DESC, c.course_name
                    )
                    SELECT CAST(c.semester_number AS integer) AS "semesterNumber",
                           (ARRAY_AGG(c.course_code ORDER BY (c.department_id = :departmentId) DESC,
                                      c.semester DESC, c.course_code))[1] AS "courseCode",
                           (ARRAY_AGG(c.course_name ORDER BY (c.department_id = :departmentId) DESC,
                                      c.semester DESC, c.course_code, c.course_name))[1] AS "courseName",
                           MODE() WITHIN GROUP (ORDER BY c.course_type_name) AS "courseTypeName",
                           MODE() WITHIN GROUP (ORDER BY c.credits) AS "credits"
                    FROM counted c JOIN titles t ON t.course_code = c.course_code
                    GROUP BY c.semester_number, t.title
                    HAVING COUNT(DISTINCT c.person) >= :minStudents
                    ORDER BY c.semester_number, COUNT(DISTINCT c.person) DESC, MIN(c.course_code)
                    """,
            nativeQuery = true)
    java.util.List<CourseTrendRow> findCourseTrends(
            @Param("memberId") Long memberId,
            @Param("departmentId") Long departmentId,
            @Param("departmentIds") java.util.Collection<Long> departmentIds,
            @Param("courseTypes") java.util.Collection<String> courseTypes,
            @Param("sinceSemester") String sinceSemester,
            @Param("fromSemesterNumber") int fromSemesterNumber,
            @Param("minStudents") int minStudents);

    /**
     * 전공 과목이 대부분 겹치는 다른 학과를 찾는다. 두 명 이상 들은 과목을 이름으로 비교하고, 과목이 적은 쪽을 기준으로 비율을 잰다.
     */
    @Query(
            value =
                    """
                    WITH major AS (
                        SELECT t.department_id AS dept,
                               regexp_replace(replace(c.course_name, '<영어>', ''), '\\s', '', 'g') AS title
                        FROM transcript t JOIN course_record c ON c.transcript_id = t.id
                        WHERE t.deleted_at IS NULL AND c.course_name IS NOT NULL
                          AND COALESCE(c.original_course_type_name, c.course_type_name) IN (:courseTypes)
                        GROUP BY 1, 2
                        HAVING COUNT(DISTINCT t.id) >= 2
                    ), size AS (
                        SELECT dept, COUNT(*) AS courses FROM major GROUP BY dept
                    )
                    SELECT other.dept
                    FROM major mine
                    JOIN major other ON other.title = mine.title AND other.dept <> mine.dept
                    JOIN size mine_size ON mine_size.dept = mine.dept
                    JOIN size other_size ON other_size.dept = other.dept
                    WHERE mine.dept = :departmentId
                    GROUP BY other.dept, mine_size.courses, other_size.courses
                    HAVING COUNT(*) >= :minShared
                       AND COUNT(*) * 100 >= :minPercent * LEAST(mine_size.courses, other_size.courses)
                    """,
            nativeQuery = true)
    java.util.List<Long> findDepartmentIdsSharingCourses(
            @Param("departmentId") Long departmentId,
            @Param("courseTypes") java.util.Collection<String> courseTypes,
            @Param("minShared") int minShared,
            @Param("minPercent") int minPercent);

    /** 회원별 주전공 학과 ID만 읽는다(삭제된 성적표·학과 미연결 제외). */
    @Query("select t.memberId, t.departmentId from Transcript t"
            + " where t.memberId in :memberIds and t.departmentId is not null")
    java.util.List<Object[]> findDepartmentIdsByMemberIds(@Param("memberIds") java.util.Collection<Long> memberIds);

    @Query("SELECT t.completedSemesters FROM Transcript t WHERE t.memberId = :memberId")
    Optional<Integer> findCompletedSemestersByMemberId(@Param("memberId") Long memberId);

    /** 회원별 등록 정규학기 수만 읽는다(삭제된 성적표 제외). */
    @Query("select t.memberId, t.completedSemesters from Transcript t where t.memberId in :memberIds")
    java.util.List<Object[]> findCompletedSemestersByMemberIds(
            @Param("memberIds") java.util.Collection<Long> memberIds);

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.id = :id")
    Optional<Transcript> findWithCourseRecordsById(@Param("id") Long id);

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.memberId = :memberId")
    Optional<Transcript> findWithCourseRecordsByMemberId(@Param("memberId") Long memberId);
}
