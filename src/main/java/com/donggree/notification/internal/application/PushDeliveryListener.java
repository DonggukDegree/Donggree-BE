package com.donggree.notification.internal.application;

import com.donggree.notification.internal.application.event.NotificationCreatedEvent;
import com.donggree.notification.internal.domain.Notification;
import com.donggree.notification.internal.domain.NotificationPreferences;
import com.donggree.notification.internal.domain.NotificationRepository;
import com.donggree.notification.internal.domain.NotificationSettingRepository;
import com.donggree.notification.internal.domain.PushSubscription;
import com.donggree.notification.internal.domain.PushSubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * 저장된 알림을 회원의 기기로 보낸다.
 *
 * <p>다른 수신기와 달리 {@code @ApplicationModuleListener}를 쓰지 않는다. 그 안의 트랜잭션이 외부 푸시 서버의 응답을 기다리는
 * 동안 DB 연결을 붙잡아, 여러 명에게 보낼 때 다른 요청이 연결을 얻지 못할 수 있기 때문이다. 조회와 삭제만 각각 짧게 처리한다.
 * 기기 전송에 실패해도 알림 목록에는 남아 있으므로 다시 보내지 않는다.
 */
@Component
@RequiredArgsConstructor
public class PushDeliveryListener {

    private final NotificationRepository notificationRepository;
    private final NotificationSettingRepository settingRepository;
    private final PushSubscriptionRepository subscriptionRepository;
    private final PushClient pushClient;
    private final NotificationClock clock;

    @Async
    @TransactionalEventListener
    public void on(NotificationCreatedEvent event) {
        if (pushClient.publicKey() == null) return;
        Notification notification =
                notificationRepository.findById(event.notificationId()).orElse(null);
        if (notification == null) return;
        Long memberId = notification.getMemberId();
        if (!NotificationPreferences.from(settingRepository.findByKeyMemberId(memberId))
                .allowsPushAt(clock.now().toLocalTime())) {
            return;
        }
        for (PushSubscription device : subscriptionRepository.findByMemberIdOrderByCreatedAtDescIdDesc(memberId)) {
            if (pushClient.push(device, notification) == PushClient.Result.GONE) {
                subscriptionRepository.deleteById(device.getId());
            }
        }
    }
}
