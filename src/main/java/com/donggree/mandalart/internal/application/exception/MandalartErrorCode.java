package com.donggree.mandalart.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum MandalartErrorCode implements BaseErrorCode {
    STALE(HttpStatus.CONFLICT, "MANDALART409_1", "다른 화면에서 저장한 내용이 있어요. 최신 만다라트를 다시 열어 주세요.");
    private final HttpStatus status;
    private final String code;
    private final String message;
}
