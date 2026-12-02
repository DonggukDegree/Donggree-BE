package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.command.FenceCompletionCommand;
import jakarta.validation.constraints.*;

/** @param state 완성한 판 상태. 판정에는 울타리('1')만 쓴다. */
public record FenceCompletionRequest(
        @NotBlank @Size(max = 1000) String token, @NotBlank @Size(max = 300) @Pattern(regexp = "[012]+") String state) {
    public FenceCompletionCommand toCommand() {
        return new FenceCompletionCommand(token, state);
    }
}
