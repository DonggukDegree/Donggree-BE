package com.donggree.roadmap.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum RoadmapErrorCode implements BaseErrorCode {
    INVALID_PLAN(HttpStatus.BAD_REQUEST, "ROADMAP400_1", "수강 계획을 확인해주세요."),

    DEPARTMENT_NOT_AVAILABLE(HttpStatus.BAD_REQUEST, "ROADMAP400_2", "선택할 수 없는 학과예요."),

    DEPARTMENT_REQUIRED(HttpStatus.NOT_FOUND, "ROADMAP404_1", "학과를 먼저 선택해주세요."),

    FRESHMAN_ONLY(HttpStatus.CONFLICT, "ROADMAP409_1", "성적표가 없는 신입생만 로드맵에서 학과를 선택할 수 있어요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
