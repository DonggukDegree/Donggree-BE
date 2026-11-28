package com.donggree.mystery.internal.presentation.dto;

import com.donggree.mystery.internal.application.command.MysteryGuestGuessCommand;
import com.donggree.mystery.internal.domain.MysteryData.Guess;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public record MysteryGuestGuessRequest(
        @NotNull LocalDate gameDate,
        @Size(max = 20000) String progressToken,
        @NotBlank @Size(max = 40) String departmentId,
        @NotBlank @Size(max = 40) String buildingId,
        @NotBlank @Size(max = 40) String methodId) {
    public MysteryGuestGuessCommand toCommand() {
        return new MysteryGuestGuessCommand(gameDate, progressToken, new Guess(departmentId, buildingId, methodId));
    }
}
