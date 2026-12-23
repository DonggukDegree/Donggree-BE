package com.donggree.notification.internal.domain;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationSettingRepository extends JpaRepository<NotificationSetting, NotificationSetting.Key> {

    List<NotificationSetting> findByKeyMemberId(Long memberId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM NotificationSetting s WHERE s.key.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);
}
