package com.donggree.commute.internal.application.readmodel;

import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorStatus;

/** @param myReport 내가 최근에 알려준 상태(멈췄으면 true). 없으면 null */
public record EscalatorReadModel(Escalator escalator, EscalatorStatus status, Boolean myReport) {}
