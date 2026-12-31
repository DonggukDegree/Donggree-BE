package com.donggree.mandalart.internal.application.command;

import com.donggree.mandalart.internal.domain.Plan;

public record SaveMandalart(Long version, Plan plan) {}
