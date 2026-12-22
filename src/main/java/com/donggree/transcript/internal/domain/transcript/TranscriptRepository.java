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
