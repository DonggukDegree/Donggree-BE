package com.donggree.fence.internal.domain;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface FencePlayerRepository extends JpaRepository<FencePlayer, Long> {
    @Modifying
    @Query(value = "INSERT INTO fence_player (member_id) VALUES (:memberId) ON CONFLICT DO NOTHING", nativeQuery = true)
    int createIfAbsent(@Param("memberId") Long memberId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM FencePlayer p WHERE p.memberId = :memberId")
    Optional<FencePlayer> lockByMemberId(@Param("memberId") Long memberId);
}
