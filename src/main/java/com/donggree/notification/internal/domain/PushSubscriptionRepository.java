package com.donggree.notification.internal.domain;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PushSubscriptionRepository extends JpaRepository<PushSubscription, Long> {

    /** 같은 기기는 한 줄만 둔다. 다른 회원으로 로그인해 다시 등록하면 그 회원의 기기로 바뀐다. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
            value = "INSERT INTO push_subscription (member_id, endpoint, p256dh, auth, created_at) "
                    + "VALUES (:memberId, :endpoint, :p256dh, :auth, :createdAt) "
                    + "ON CONFLICT (endpoint) DO UPDATE SET member_id = EXCLUDED.member_id, "
                    + "p256dh = EXCLUDED.p256dh, auth = EXCLUDED.auth, created_at = EXCLUDED.created_at",
            nativeQuery = true)
    int upsert(
            @Param("memberId") Long memberId,
            @Param("endpoint") String endpoint,
            @Param("p256dh") String p256dh,
            @Param("auth") String auth,
            @Param("createdAt") LocalDateTime createdAt);

    List<PushSubscription> findByMemberIdOrderByCreatedAtDescIdDesc(Long memberId);

    @Query("SELECT DISTINCT s.memberId FROM PushSubscription s")
    List<Long> findSubscribedMemberIds();

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PushSubscription s WHERE s.memberId = :memberId AND s.endpoint = :endpoint")
    int deleteDevice(@Param("memberId") Long memberId, @Param("endpoint") String endpoint);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM PushSubscription s WHERE s.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);
}
