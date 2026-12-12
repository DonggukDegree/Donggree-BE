package com.donggree.place.internal.domain;

import com.donggree.place.internal.domain.enums.PlaceStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PlaceBookmarkRepository extends JpaRepository<PlaceBookmark, PlaceBookmark.Key> {

    /** 회원의 북마크 장소 ID(최근 북마크 먼저). 숨긴 장소는 빼고, 숨김 해제하면 다시 보인다. */
    @Query("select b.key.placeId from PlaceBookmark b where b.key.memberId = :memberId "
            + "and exists (select 1 from Place p where p.id = b.key.placeId and p.status = :visible) "
            + "order by b.createdAt desc, b.key.placeId desc")
    List<Long> findPlaceIds(@Param("memberId") Long memberId, @Param("visible") PlaceStatus visible);

    default List<Long> findVisiblePlaceIds(Long memberId) {
        return findPlaceIds(memberId, PlaceStatus.VISIBLE);
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from PlaceBookmark b where b.key.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);
}
