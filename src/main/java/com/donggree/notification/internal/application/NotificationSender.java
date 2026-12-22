package com.donggree.notification.internal.application;

import com.donggree.notification.internal.application.event.NotificationCreatedEvent;
import com.donggree.notification.internal.domain.NotificationMessage;
import com.donggree.notification.internal.domain.NotificationPreferences;
import com.donggree.notification.internal.domain.NotificationRepository;
import com.donggree.notification.internal.domain.NotificationSettingRepository;
import com.donggree.notification.internal.domain.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 알림을 만든다. 받지 않기로 한 회원은 건너뛰고, 새로 만든 알림만 커밋 뒤 기기로 보낸다. */
@Service
@RequiredArgsConstructor
public class NotificationSender {

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository settingRepository;
    private final PushSubscriptionRepository subscriptionRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final NotificationClock clock;

    /** @return 새로 만들었으면 true. 수신을 껐거나 이미 보낸 알림이면 false */
    @Transactional
    public boolean send(Long memberId, NotificationMessage message) {
        if (!NotificationPreferences.from(settingRepository.findByKeyMemberId(memberId))
                .accepts(message.topic())) {
            return false;
        }
        int inserted = notificationRepository.insert(
                memberId, message.topic().name(), message.title(), message.link(), message.dedupKey(), clock.now());
        if (inserted == 0) return false;
        notificationRepository
                .findByMemberIdAndDedupKey(memberId, message.dedupKey())
                .ifPresent(saved -> eventPublisher.publishEvent(new NotificationCreatedEvent(saved.getId())));
        return true;
    }

    /** 기기 알림을 허용한 회원 모두에게 보낸다. @return 새로 만든 알림 수 */
    @Transactional
    public int sendToSubscribers(NotificationMessage message) {
        int created = 0;
        for (Long memberId : subscriptionRepository.findSubscribedMemberIds()) {
            if (send(memberId, message)) created++;
        }
        return created;
    }
}
