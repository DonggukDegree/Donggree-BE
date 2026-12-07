package com.donggree.transcript.internal.domain.transcript;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface TranscriptRepository extends JpaRepository<Transcript, Long> {

    Optional<Transcript> findByMemberId(Long memberId);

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

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.id = :id")
    Optional<Transcript> findWithCourseRecordsById(@Param("id") Long id);

    @Query("SELECT t FROM Transcript t LEFT JOIN FETCH t.courseRecords WHERE t.memberId = :memberId")
    Optional<Transcript> findWithCourseRecordsByMemberId(@Param("memberId") Long memberId);
}
