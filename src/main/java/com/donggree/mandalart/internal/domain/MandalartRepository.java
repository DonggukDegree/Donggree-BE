package com.donggree.mandalart.internal.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MandalartRepository extends JpaRepository<Mandalart, Long> {
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Mandalart m where m.memberId = :id")
    int deleteByMember(@Param("id") Long id);
}
