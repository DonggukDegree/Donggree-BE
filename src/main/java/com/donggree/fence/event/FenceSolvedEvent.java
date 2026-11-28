package com.donggree.fence.event;

import java.time.LocalDate;

/** 회원이 판 하나를 완성했다. 같은 날 여러 판을 풀어도 보상은 포인트 모듈이 날짜별 한 번만 준다. */
public record FenceSolvedEvent(Long memberId, LocalDate solvedDate) {}
