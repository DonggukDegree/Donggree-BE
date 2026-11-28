package com.donggree.fence.internal.presentation.dto;

import com.donggree.fence.internal.application.command.FenceHintCommand;
import jakarta.validation.constraints.*;

/** @param state 변마다 '0' 미정, '1' 울타리, '2' X(가로변 다음 세로변, 행 우선) */
public record FenceHintRequest(
        @NotBlank @Size(max = 1000) String token, @NotBlank @Size(max = 300) @Pattern(regexp = "[012]+") String state) {
    public FenceHintCommand toCommand() {
        return new FenceHintCommand(token, state);
    }
}
