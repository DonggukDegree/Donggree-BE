package com.donggree.user.internal.domain.enums;

/**
 * 회원 역할이자 회원 유형. 기존 ADMIN은 V14_2에서 SUPER_ADMIN으로 바뀌었다.
 * 관리자 권한은 RoleHierarchy(SUPER_ADMIN이 ADMIN 포함)로, 기능 판정은 DB의 회원 상태로 한다.
 */
public enum Role {
    /** 동국대 학생 */
    STUDENT,
    /** 교직원. 관리자 승인 전에는 외부인과 같은 권한이다 */
    STAFF,
    /** 외부인 */
    EXTERNAL,
    /** 전체 관리자. 학생 기능도 모두 쓴다 */
    SUPER_ADMIN;

    /** 졸업 판정·성적표·학업정보·학교 이메일 인증 같은 동국대 학생 기능을 쓸 수 있는 역할인지. */
    public boolean isDonggukStudent() {
        return this == STUDENT || this == SUPER_ADMIN;
    }
}
