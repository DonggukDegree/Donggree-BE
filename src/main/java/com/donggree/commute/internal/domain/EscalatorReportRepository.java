package com.donggree.commute.internal.domain;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EscalatorReportRepository extends JpaRepository<EscalatorReport, EscalatorReport.Key> {

    List<EscalatorReport> findByReportedAtAfterOrderByReportedAtDesc(LocalDateTime after);

    /** 같은 회원이 동시에 두 번 눌러도 한 건으로 남도록 넣거나 바꾼다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "INSERT INTO escalator_report (member_id, escalator, is_stopped, reported_at) "
                    + "VALUES (:memberId, :escalator, :stopped, :at) "
                    + "ON CONFLICT (member_id, escalator) "
                    + "DO UPDATE SET is_stopped = excluded.is_stopped, reported_at = excluded.reported_at",
            nativeQuery = true)
    void upsert(
            @Param("memberId") Long memberId,
            @Param("escalator") String escalator,
            @Param("stopped") boolean stopped,
            @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM EscalatorReport r WHERE r.key.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM EscalatorReport r WHERE r.reportedAt < :before")
    int deleteReportedBefore(@Param("before") LocalDateTime before);
}
