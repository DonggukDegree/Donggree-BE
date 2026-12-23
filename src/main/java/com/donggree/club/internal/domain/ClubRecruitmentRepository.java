package com.donggree.club.internal.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClubRecruitmentRepository extends JpaRepository<ClubRecruitment, Long> {

    String CURRENT_AND_VISIBLE = "and r.alwaysOpen = false and r.closedEarly = false "
            + "and r.id = (select max(latest.id) from ClubRecruitment latest where latest.clubId = r.clubId) "
            + "and exists (select 1 from Club c where c.id = r.clubId and c.hiddenAt is null)";

    /** 동아리의 가장 최근 모집 건. */
    Optional<ClubRecruitment> findTopByClubIdOrderByIdDesc(Long clubId);

    /** 이 동아리가 이 기수를 모집한 적이 있는지(기수별 모집 포인트 1회 판단). */
    boolean existsByClubIdAndGeneration(Long clubId, Integer generation);

    /** 이 기간에 시작하는 공개 동아리의 현재(가장 최근) 모집. */
    @Query("select r from ClubRecruitment r where r.startsAt >= :from and r.startsAt < :to " + CURRENT_AND_VISIBLE)
    List<ClubRecruitment> findStarting(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    /** 이 기간에 마감하는(시작 시각 제외, 끝 시각 포함) 공개 동아리의 현재 모집. */
    @Query("select r from ClubRecruitment r where r.endsAt > :from and r.endsAt <= :to " + CURRENT_AND_VISIBLE)
    List<ClubRecruitment> findEnding(@Param("from") LocalDateTime from, @Param("to") LocalDateTime to);
}
