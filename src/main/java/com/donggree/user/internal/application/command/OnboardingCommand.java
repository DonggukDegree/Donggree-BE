package com.donggree.user.internal.application.command;

import com.donggree.user.internal.domain.enums.MemberType;

/**
 * 온보딩 입력. 학번은 동국대 학생일 때만 쓰고 교직원·외부인이면 무시한다.
 *
 * @param memberType 회원 유형(필수)
 * @param studentId  학번. 학생이면 필수
 * @param name       이름
 * @param staffDepartment 교직원이 적은 담당 학과. 교직원이 아니면 무시하고, 없으면 저장하지 않는다
 */
public record OnboardingCommand(MemberType memberType, String studentId, String name, String staffDepartment) {}
