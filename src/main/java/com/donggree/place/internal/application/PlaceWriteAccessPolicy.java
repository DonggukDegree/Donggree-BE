package com.donggree.place.internal.application;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.place.internal.application.exception.PlaceErrorCode;
import com.donggree.user.WriteAccess;

/**
 * 동글맵 쓰기(장소 등록·정보 수정, 리뷰 작성·수정, 장소·리뷰 신고) 권한 판정 결과를 에러 코드로 바꾼다.
 * 학생 인증 전 학생은 기존 PLACE403_1, 승인 전 교직원은 PLACE403_3, 외부인은 PLACE403_4다.
 */
final class PlaceWriteAccessPolicy {

    private PlaceWriteAccessPolicy() {}

    static void require(WriteAccess access) {
        switch (access) {
            case ALLOWED -> {}
            case STUDENT_VERIFICATION_REQUIRED -> throw new GeneralException(PlaceErrorCode.VERIFICATION_REQUIRED);
            case STAFF_APPROVAL_PENDING -> throw new GeneralException(PlaceErrorCode.STAFF_APPROVAL_REQUIRED);
            case READ_ONLY -> throw new GeneralException(PlaceErrorCode.WRITE_NOT_ALLOWED);
        }
    }
}
