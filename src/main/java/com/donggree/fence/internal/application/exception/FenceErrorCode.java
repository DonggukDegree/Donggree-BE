package com.donggree.fence.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.*;
import org.springframework.http.HttpStatus;

@Getter
@AllArgsConstructor
public enum FenceErrorCode implements BaseErrorCode {
    INVALID_SIZE(HttpStatus.BAD_REQUEST, "FENCE400_1", "5×5, 7×7, 10×10 중에서 골라주세요."),
    INVALID_PUZZLE(HttpStatus.BAD_REQUEST, "FENCE400_2", "판 정보를 확인할 수 없어요. 새 판을 시작해주세요."),
    INVALID_STATE(HttpStatus.BAD_REQUEST, "FENCE400_3", "울타리 상태가 판과 맞지 않아요."),
    NOT_SOLVED(HttpStatus.BAD_REQUEST, "FENCE400_4", "아직 울타리가 완성되지 않았어요."),
    INVALID_ELAPSED(HttpStatus.BAD_REQUEST, "FENCE400_5", "풀이 시간을 확인할 수 없어요. 새 판을 시작해주세요."),
    EXPIRED(HttpStatus.CONFLICT, "FENCE409_1", "오래된 판이에요. 새 판을 시작해주세요."),
    HINT_LIMIT(HttpStatus.CONFLICT, "FENCE409_2", "이 판의 힌트를 모두 사용했어요."),
    BUSY(HttpStatus.SERVICE_UNAVAILABLE, "FENCE503_1", "판을 만드는 요청이 많아요. 잠시 후 다시 시도해주세요.");
    private final HttpStatus status;
    private final String code;
    private final String message;
}
