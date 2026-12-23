package com.donggree.campus.internal.domain;

import java.time.LocalDate;

/** 학사일정 한 건. 하루짜리 일정은 시작일과 종료일이 같다. */
public record AcademicEvent(String title, LocalDate startsOn, LocalDate endsOn) {}
