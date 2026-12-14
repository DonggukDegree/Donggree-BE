package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.command.FenceCompletionCommand;
import jakarta.validation.constraints.*;

/**
 * @param state 완성한 판 상태. 판정에는 울타리('1')만 쓴다.
 * @param elapsedSeconds 판을 받은 뒤 완성할 때까지 브라우저에서 잰 초. 이전 클라이언트는 생략할 수 있다.
 */
public record FenceCompletionRequest(
        @NotBlank @Size(max = 1000) String token,
        @NotBlank @Size(max = 300) @Pattern(regexp = "[012]+") String state,
        @Positive Integer elapsedSeconds) {
    public FenceCompletionCommand toCommand() {
        return new FenceCompletionCommand(token, state, elapsedSeconds);
    }
}
