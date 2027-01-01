package com.donggree.transcript.internal.domain.transcript;

/** 기존 수강 기록은 ID로 연결하고, 새 과목만 ID를 비운다. */
public record CourseRecordEdit(Long recordId, CourseRecordData data) {}
