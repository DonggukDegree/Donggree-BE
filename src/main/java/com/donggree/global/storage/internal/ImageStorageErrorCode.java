package com.donggree.global.storage.internal;

import com.donggree.global.apiPayload.code.BaseErrorCode;
import com.donggree.global.apiPayload.exception.GeneralException;
import lombok.AllArgsConstructor;
import lombok.Getter;
import org.springframework.http.HttpStatus;

/** 이미지 저장소(디스크·R2) 장애. 원인(권한·버킷·연결)은 응답이 아닌 진단 로그의 aws_* 필드로 구분한다. */
@Getter
@AllArgsConstructor
public enum ImageStorageErrorCode implements BaseErrorCode {
    UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "IMAGE503_1", "사진 저장소에 연결하지 못했어요. 잠시 후 다시 시도해주세요.");

    private final HttpStatus status;
    private final String code;
    private final String message;

    /** 저장소 작업(save·load·delete) 실패를 원인과 함께 감싼다. stage는 image_storage_<작업>으로 남는다. */
    static GeneralException failure(String operation, Throwable cause) {
        return new GeneralException(UNAVAILABLE, cause, "image_storage_" + operation);
    }
}
