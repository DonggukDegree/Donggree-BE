package com.donggree.transcript.internal.application.command;

import com.donggree.transcript.internal.domain.transcript.CourseRecordEdit;
import java.util.List;

/** 삭제 목록을 생략한 이전 화면의 요청과 빈 목록을 보낸 새 화면의 요청을 구별한다. */
public record CourseRecordUpdateCommand(List<CourseRecordEdit> courses, List<Long> deletedRecordIds) {}
