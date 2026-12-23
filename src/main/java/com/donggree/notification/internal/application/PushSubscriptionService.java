package com.donggree.notification.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.notification.internal.application.command.PushSubscriptionCommand;
import com.donggree.notification.internal.application.exception.NotificationErrorCode;
import com.donggree.notification.internal.domain.PushEndpoint;
import com.donggree.notification.internal.domain.PushSubscriptionRepository;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 기기 알림 구독 등록과 해제. */
@Service
@RequiredArgsConstructor
public class PushSubscriptionService {

    /** 한 회원이 쓰는 기기 수로 충분한 값. 넘으면 오래된 기기부터 지운다. */
    static final int MAX_DEVICES = 10;

    private static final int PUBLIC_KEY_LENGTH = 65;
    private static final int AUTH_LENGTH = 16;

    private final PushSubscriptionRepository subscriptionRepository;
    private final PushClient pushClient;
    private final NotificationClock clock;

    /** 브라우저 구독에 쓰는 서버 공개 키. 서버에 웹 푸시가 설정되지 않았으면 null */
    public String getPublicKey() {
        return pushClient.publicKey();
    }

    @Transactional
    public void subscribe(Long memberId, PushSubscriptionCommand command) {
        if (!PushEndpoint.isAllowed(command.endpoint())
                || !hasLength(command.p256dh(), PUBLIC_KEY_LENGTH)
                || !hasLength(command.auth(), AUTH_LENGTH)) {
            throw new GeneralException(NotificationErrorCode.INVALID_SUBSCRIPTION);
        }
        subscriptionRepository.upsert(memberId, command.endpoint(), command.p256dh(), command.auth(), clock.now());
        var devices = subscriptionRepository.findByMemberIdOrderByCreatedAtDescIdDesc(memberId);
        if (devices.size() > MAX_DEVICES) {
            subscriptionRepository.deleteAll(devices.subList(MAX_DEVICES, devices.size()));
        }
    }

    @Transactional
    public void unsubscribe(Long memberId, String endpoint) {
        subscriptionRepository.deleteDevice(memberId, endpoint);
    }

    private static boolean hasLength(String base64Url, int length) {
        try {
            return Base64.getUrlDecoder().decode(base64Url).length == length;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
