package com.donggree.club.internal.domain;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ClubImageRepository extends JpaRepository<ClubImage, Long> {

    Optional<ClubImage> findByStoredName(String storedName);

    /** 동아리에 연결된 사진(순서대로). */
    List<ClubImage> findByClubIdOrderBySortOrderAsc(Long clubId);

    /** 여러 동아리의 연결된 사진(동아리별 순서대로). */
    List<ClubImage> findByClubIdInOrderByClubIdAscSortOrderAsc(Collection<Long> clubIds);

    /**
     * 정리 대상: 동아리에 연결되지 않은 채 기준 시각 이전에 올렸고 검토 중 요청 값에도 없는 동아리 사진.
     * 요청 값(after_value)의 photos.imageIds 배열에 이 ID가 있으면 남긴다.
     */
    @Query(
            value = "SELECT i.* FROM club_image i WHERE i.club_id IS NULL AND i.purpose = 'CLUB' "
                    + "AND i.created_at < :before AND NOT EXISTS (SELECT 1 FROM club_request r "
                    + "WHERE r.status = 'PENDING' AND r.after_value -> 'photos' -> 'imageIds' @> to_jsonb(i.id))",
            nativeQuery = true)
    List<ClubImage> findExpiredUnattached(@Param("before") LocalDateTime before);

    /**
     * 정리 대상: 기준 시각 이전에 올렸고 어느 배너의 PC·모바일 이미지 주소에도 쓰이지 않는 배너 사진.
     * 배너는 이미지 주소 문자열을 저장하므로, 공개 주소가 바뀌어도 맞도록 주소 끝이 저장 키와 같은지로 판단한다.
     */
    @Query(
            value = "SELECT i.* FROM club_image i WHERE i.purpose = 'BANNER' AND i.created_at < :before "
                    + "AND NOT EXISTS (SELECT 1 FROM club_banner b "
                    + "WHERE right(b.image_url, length(i.stored_name)) = i.stored_name "
                    + "OR right(b.mobile_image_url, length(i.stored_name)) = i.stored_name)",
            nativeQuery = true)
    List<ClubImage> findExpiredUnusedBanners(@Param("before") LocalDateTime before);
}
