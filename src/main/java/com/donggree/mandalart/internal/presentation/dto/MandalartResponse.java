package com.donggree.mandalart.internal.presentation.dto;

import com.donggree.mandalart.internal.application.readmodel.MandalartReadModel;
import java.util.List;

public record MandalartResponse(Long version, String theme, String font, List<List<String>> goals, List<Boolean> done) {
    public static MandalartResponse from(MandalartReadModel model) {
        var plan = model.plan();
        return new MandalartResponse(model.version(), plan.theme(), plan.font(), plan.goals(), plan.done());
    }
}
