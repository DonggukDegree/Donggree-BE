package com.donggree.user.internal.application.command;

import com.donggree.user.internal.domain.enums.MemberType;

/**
 * 온보딩 입력. 학번은 동국대 학생일 때만 쓰고 교직원·외부인이면 무시한다.
 *
 * @param memberType 회원 유형(필수)
 * @param studentId  학번. 학생이면 필수
 * @param name       이름
 */
public record OnboardingCommand(MemberType memberType, String studentId, String name) {}
