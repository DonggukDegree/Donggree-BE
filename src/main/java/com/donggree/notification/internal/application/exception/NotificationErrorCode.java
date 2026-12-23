package com.donggree.notification.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum NotificationErrorCode implements BaseErrorCode {
    INVALID_SUBSCRIPTION(HttpStatus.BAD_REQUEST, "NOTIFICATION400_1", "이 브라우저에서는 알림을 받을 수 없어요."),
    INVALID_MESSAGE(HttpStatus.BAD_REQUEST, "NOTIFICATION400_2", "알림 종류, 문구(100자 이하), 동그리 안의 경로를 확인해주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;
}
