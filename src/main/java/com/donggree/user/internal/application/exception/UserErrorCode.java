package com.donggree.user.internal.application.exception;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * 사용자 관련 에러 코드.
 */
@Getter
@AllArgsConstructor
public enum UserErrorCode implements BaseErrorCode {
    MEMBER_NOT_FOUND(HttpStatus.NOT_FOUND, "USER404_1", "존재하지 않는 회원입니다."),

    INVALID_SUSPENSION(HttpStatus.BAD_REQUEST, "USER400_1", "정지 일수를 확인해주세요. 1일 이상이어야 합니다."),

    STUDENT_ID_REQUIRED(HttpStatus.BAD_REQUEST, "USER400_2", "동국대 학생은 학번을 입력해주세요."),

    ALREADY_ONBOARDED(HttpStatus.CONFLICT, "USER409_1", "이미 온보딩이 완료된 회원입니다."),

    DUPLICATE_STUDENT_ID(HttpStatus.CONFLICT, "USER409_2", "이미 다른 계정에서 본인 인증한 학번입니다."),

    IDENTITY_ALREADY_VERIFIED(HttpStatus.CONFLICT, "USER409_3", "본인 인증 완료 후에는 학번과 이름을 변경할 수 없습니다."),

    NOT_ONBOARDED(HttpStatus.CONFLICT, "USER409_4", "온보딩을 먼저 완료해야 합니다."),

    PDF_OWNER_MISMATCH(HttpStatus.FORBIDDEN, "USER403_1", "타인의 성적표 PDF를 업로드할 수 없습니다."),

    // 교직원·외부인(승인 여부 무관)과 온보딩 전 회원의 졸업 판정·성적표·학업정보·학교 이메일 인증 요청.
    DONGGUK_STUDENT_ONLY(HttpStatus.FORBIDDEN, "USER403_2", "동국대 학생만 이용할 수 있어요."),

    MEMBER_TYPE_CHANGE_NOT_ALLOWED(HttpStatus.CONFLICT, "USER409_5", "회원 유형을 변경할 수 없어요."),

    NOT_PENDING_STAFF(HttpStatus.CONFLICT, "USER409_6", "승인 대기 중인 교직원이 아니에요."),
    ;

    private final HttpStatus status;
    private final String code;
    private final String message;
}
