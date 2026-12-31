/** 2027 만다라트. 회원 ID는 인증 정보와 탈퇴 이벤트에서만 받는다. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"global :: api", "global :: auth", "global :: entity", "user", "user :: event"})
package com.donggree.mandalart;
