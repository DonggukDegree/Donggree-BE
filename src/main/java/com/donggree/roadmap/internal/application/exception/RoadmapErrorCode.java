package com.donggree.roadmap.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum RoadmapErrorCode implements BaseErrorCode {
    INVALID_PLAN(HttpStatus.BAD_REQUEST, "ROADMAP400_1", "수강 계획을 확인해주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
