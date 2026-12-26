package com.donggree.mandalart.internal.presentation.dto;

import com.donggree.global.apiPayload.code.GeneralErrorCode;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.mandalart.internal.application.command.SaveMandalart;
import com.donggree.mandalart.internal.domain.Plan;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record MandalartRequest(
        @PositiveOrZero Long version, String theme, String font, List<List<String>> goals, List<Boolean> done) {
    public SaveMandalart toCommand() {
        try {
            return new SaveMandalart(version, new Plan(theme, font, goals, done));
        } catch (IllegalArgumentException e) {
            throw new GeneralException(GeneralErrorCode.VALID_FAIL);
        }
    }
}
