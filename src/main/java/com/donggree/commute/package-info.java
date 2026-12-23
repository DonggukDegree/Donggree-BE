/** 등굣길 상태. 역 에스컬레이터가 멈췄는지 서울교통공사 데이터와 회원 제보로 알려준다. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"global :: api", "global :: auth", "user", "user :: event"})
package com.donggree.commute;
