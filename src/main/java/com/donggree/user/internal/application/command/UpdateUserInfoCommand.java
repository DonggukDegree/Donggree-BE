package com.donggree.user.internal.application.command;

import com.donggree.user.internal.domain.enums.MemberType;

/**
 * 프로필 수정 입력. 학번은 동국대 학생(SUPER_ADMIN 포함)일 때만 쓰고 교직원·외부인이면 무시한다.
 *
 * @param memberType 바꿀 회원 유형. null이거나 지금과 같으면 유지
 * @param staffDepartment 외부인이 교직원으로 바꿀 때 적은 담당 학과. 그 밖에는 무시한다
 */
public record UpdateUserInfoCommand(
        MemberType memberType, String studentId, String name, String nickname, String staffDepartment) {}
