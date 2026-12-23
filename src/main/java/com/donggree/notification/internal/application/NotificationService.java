package com.donggree.notification.internal.application;

import com.donggree.notification.internal.application.readmodel.NotificationReadModel;
import com.donggree.notification.internal.domain.NotificationPreferences;
import com.donggree.notification.internal.domain.NotificationRepository;
import com.donggree.notification.internal.domain.NotificationSetting;
import com.donggree.notification.internal.domain.NotificationSettingRepository;
import com.donggree.notification.internal.domain.NotificationTopic;
import com.donggree.notification.internal.domain.PushSubscriptionRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 내 알림 목록과 읽음, 수신 설정. 조회와 변경이 모두 짧은 회원 본인 데이터라 한 서비스로 둔다. */
@Service
@RequiredArgsConstructor
public class NotificationService {

    static final int LIST_SIZE = 50;
    static final int RETENTION_DAYS = 90;

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository settingRepository;
    private final PushSubscriptionRepository subscriptionRepository;
    private final NotificationClock clock;

    /** 최근 알림 {@value #LIST_SIZE}건(최신순). */
    @Transactional(readOnly = true)
    public List<NotificationReadModel> getNotifications(Long memberId) {
        return notificationRepository
                .findByMemberIdAndDeletedAtIsNullOrderByIdDesc(memberId, Limit.of(LIST_SIZE))
                .stream()
                .map(item -> new NotificationReadModel(
                        item.getId(),
                        item.getTopic(),
                        item.getTitle(),
                        item.getLink(),
                        item.getReadAt() != null,
                        item.getCreatedAt()))
                .toList();
    }

    /** 남의 알림이거나 이미 읽었으면 아무것도 바꾸지 않는다. */
    @Transactional
    public void markRead(Long memberId, Long notificationId) {
        notificationRepository.markRead(memberId, notificationId, clock.now());
    }

    @Transactional
    public void markAllRead(Long memberId) {
        notificationRepository.markAllRead(memberId, clock.now());
    }

    /** 남의 알림이거나 이미 지웠으면 아무것도 바꾸지 않는다. */
    @Transactional
    public void delete(Long memberId, Long notificationId) {
        notificationRepository.hide(memberId, notificationId, clock.now());
    }

    @Transactional
    public void deleteAll(Long memberId) {
        notificationRepository.hideAll(memberId, clock.now());
    }

    @Transactional(readOnly = true)
    public Map<NotificationTopic, Boolean> getSettings(Long memberId) {
        return NotificationPreferences.from(settingRepository.findByKeyMemberId(memberId))
                .values();
    }

    @Transactional
    public Map<NotificationTopic, Boolean> changeSetting(Long memberId, NotificationTopic topic, boolean on) {
        LocalDateTime now = clock.now();
        settingRepository
                .findById(new NotificationSetting.Key(memberId, topic))
                .ifPresentOrElse(
                        setting -> setting.change(on, now),
                        () -> settingRepository.save(NotificationSetting.of(memberId, topic, on, now)));
        settingRepository.flush();
        return getSettings(memberId);
    }

    @Transactional
    public void deleteAllOfMember(Long memberId) {
        notificationRepository.deleteByMember(memberId);
        settingRepository.deleteByMember(memberId);
        subscriptionRepository.deleteByMember(memberId);
    }

    /** @return 지운 알림 수 */
    @Transactional
    public int deleteExpired() {
        return notificationRepository.deleteCreatedBefore(clock.now().minusDays(RETENTION_DAYS));
    }
}
