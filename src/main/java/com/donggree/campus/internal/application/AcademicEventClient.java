package com.donggree.campus.internal.application;

import com.donggree.campus.internal.domain.AcademicEvent;
import java.util.List;

/** 학교 학사일정 조회. 학부생과 관계없는 일정은 뺀다. 실패하면 예외를 던진다. */
public interface AcademicEventClient {
    List<AcademicEvent> fetch();
}
