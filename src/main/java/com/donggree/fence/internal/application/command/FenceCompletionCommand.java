package com.donggree.fence.internal.application.command;

/** @param state 변마다 '0' 미정, '1' 울타리, '2' X. 판정에는 울타리만 쓴다.
 * @param elapsedSeconds 브라우저에서 확정한 풀이 시간. 생략 시 서버에서 잰 시간 사용.
 */
public record FenceCompletionCommand(String token, String state, Integer elapsedSeconds) {}
