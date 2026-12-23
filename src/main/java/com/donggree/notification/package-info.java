/** 회원 알림. 다른 모듈의 이벤트를 받아 알림을 저장하고, 수신을 켠 회원의 기기로 웹 푸시를 보낸다. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"global :: api", "global :: auth", "club :: event", "user :: event"})
package com.donggree.notification;
