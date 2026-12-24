package com.donggree.club.internal.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClubFavoriteRepository extends JpaRepository<ClubFavorite, ClubFavorite.Key> {

    /** 회원의 찜 동아리 ID(최근 찜 먼저). 숨긴 동아리는 빼고, 숨김 해제하면 다시 보인다. */
    @Query("select f.key.clubId from ClubFavorite f where f.key.memberId = :memberId "
            + "and not exists (select 1 from Club c where c.id = f.key.clubId and c.hiddenAt is not null) "
            + "order by f.createdAt desc, f.key.clubId desc")
    List<Long> findClubIds(@Param("memberId") Long memberId);

    @Query("select f.key.memberId from ClubFavorite f where f.key.clubId = :clubId")
    List<Long> findMemberIds(@Param("clubId") Long clubId);

    /** 동아리를 찜한 회원 수. 탈퇴 회원의 찜은 탈퇴 때 지워져 세지 않는다. */
    @Query("select count(f) from ClubFavorite f where f.key.clubId = :clubId")
    long countByClubId(@Param("clubId") Long clubId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from ClubFavorite f where f.key.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);
}
