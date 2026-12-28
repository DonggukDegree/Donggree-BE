package com.donggree.user.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 인증 관련 에러 코드.
 */
@Getter
@AllArgsConstructor
public enum AuthErrorCode implements BaseErrorCode {
    SOCIAL_CONFLICT(HttpStatus.CONFLICT, "AUTH409_1", "이미 연결된 계정입니다. 기존 로그인 수단을 확인해 주세요."),
    EXPIRED_SOCIAL_FLOW(HttpStatus.CONFLICT, "AUTH409_2", "인증이 만료되었어요. 처음부터 다시 진행해 주세요."),
    SIGNUP_MATCH(HttpStatus.CONFLICT, "AUTH409_3", "동일한 정보로 이미 가입한 계정이 있어요."),
    INVALID_SOCIAL_FLOW(HttpStatus.FORBIDDEN, "AUTH403_3", "계정을 확인할 수 없어요. 로그인 수단을 확인해 주세요."),
    INVALID_REFRESH_TOKEN(HttpStatus.UNAUTHORIZED, "AUTH401_2", "유효하지 않은 리프레시 토큰입니다."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;
}
