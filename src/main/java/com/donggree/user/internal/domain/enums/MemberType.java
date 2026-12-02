package com.donggree.user.internal.domain.enums;

/** 회원이 온보딩·프로필에서 고르는 유형. 관리자 역할(SUPER_ADMIN)은 고를 수 없다. */
public enum MemberType {
    STUDENT,
    STAFF,
    EXTERNAL;

    public Role toRole() {
        return Role.valueOf(name());
    }
}
