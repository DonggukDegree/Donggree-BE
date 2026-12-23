package com.donggree.notification.internal.application;

import com.donggree.notification.internal.domain.Notification;
import com.donggree.notification.internal.domain.PushSubscription;

/** 기기 한 대에 웹 푸시를 보낸다. */
public interface PushClient {

    enum Result {
        SENT,
        /** 구독이 만료됐거나 회원이 기기에서 알림을 껐다. */
        GONE,
        FAILED
    }

    /** 설정되지 않았으면 null */
    String publicKey();

    Result push(PushSubscription subscription, Notification notification);
}
