package com.donggree.commute.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum CommuteErrorCode implements BaseErrorCode {
    REPORT_NOT_ALLOWED(HttpStatus.FORBIDDEN, "COMMUTE403_1", "학생 인증을 마친 회원만 제보할 수 있어요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
