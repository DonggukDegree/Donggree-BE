package com.donggree.notification.internal.domain;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** @return 넣은 행 수. 같은 회원에게 같은 키의 알림이 이미 있으면 0 */
    @Modifying
    @Query(
            value = "INSERT INTO notification (member_id, topic, title, link, dedup_key, created_at) "
                    + "VALUES (:memberId, :topic, :title, :link, :dedupKey, :createdAt) "
                    + "ON CONFLICT (member_id, dedup_key) DO NOTHING",
            nativeQuery = true)
    int insert(
            @Param("memberId") Long memberId,
            @Param("topic") String topic,
            @Param("title") String title,
            @Param("link") String link,
            @Param("dedupKey") String dedupKey,
            @Param("createdAt") LocalDateTime createdAt);

    Optional<Notification> findByMemberIdAndDedupKey(Long memberId, String dedupKey);

    List<Notification> findByMemberIdOrderByIdDesc(Long memberId, Limit limit);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Notification n SET n.readAt = :at WHERE n.memberId = :memberId AND n.id = :id AND n.readAt IS NULL")
    int markRead(@Param("memberId") Long memberId, @Param("id") Long id, @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("UPDATE Notification n SET n.readAt = :at WHERE n.memberId = :memberId AND n.readAt IS NULL")
    int markAllRead(@Param("memberId") Long memberId, @Param("at") LocalDateTime at);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM Notification n WHERE n.createdAt < :before")
    int deleteCreatedBefore(@Param("before") LocalDateTime before);
}
