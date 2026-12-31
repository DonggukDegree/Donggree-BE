package com.donggree.mandalart.internal.application.readmodel;

import com.donggree.mandalart.internal.domain.Mandalart;
import com.donggree.mandalart.internal.domain.Plan;

public record MandalartReadModel(Long version, Plan plan) {
    public static MandalartReadModel from(Mandalart entity) {
        return new MandalartReadModel(entity.getVersion(), entity.getPlan());
    }
}
