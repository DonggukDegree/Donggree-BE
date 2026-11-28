/** 울타리치기(슬리더링크) 미니게임. 판은 요청마다 만들고 저장하지 않으며, 회원 통계만 보관한다. 회원은 ID로만 참조한다. */
@org.springframework.modulith.ApplicationModule(
        allowedDependencies = {"global :: api", "global :: auth", "user :: event"})
package com.donggree.fence;
