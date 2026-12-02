package com.donggree.user;

/**
 * 동글맵 장소·리뷰 쓰기(등록·수정·신고) 권한 판정 결과. 판정은 JWT가 아니라 DB의 회원 상태로 한다.
 * 동국대 학생(SUPER_ADMIN 포함)은 PDF 본인인증·학교 이메일 인증 중 하나를 마쳐야 하고, 교직원은 관리자 승인을 받아야 한다.
 */
public enum WriteAccess {
    /** 쓸 수 있다 */
    ALLOWED,
    /** 동국대 학생이지만 아직 학생 인증 전이다 */
    STUDENT_VERIFICATION_REQUIRED,
    /** 교직원이지만 관리자 승인 전이다(외부인과 같은 읽기 전용) */
    STAFF_APPROVAL_PENDING,
    /** 외부인이거나 없는·탈퇴한 회원이라 읽기만 한다 */
    READ_ONLY;

    public boolean allowed() {
        return this == ALLOWED;
    }
}
