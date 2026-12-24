package com.donggree.user;

import java.time.LocalDateTime;

/**
 * 관리자 화면용 회원 정보. 신고 대시보드의 회원 행에서 쓰며 일반 회원 화면에는 내보내지 않는다.
 *
 * @param role           회원 유형(역할). STUDENT·STAFF·EXTERNAL·SUPER_ADMIN
 * @param staffApproved  관리자 승인을 받은 교직원인지
 * @param suspendedUntil 정지 중이면 종료 시각, 아니면 null
 * @param schoolEmailVerified 학교 이메일 인증을 마쳤는지
 * @param staffDepartment 교직원이 직접 적은 담당 학과. 교직원이 아니거나 적지 않았으면 null
 */
public record MemberAdminProfile(
        Long memberId,
        String nickname,
        String name,
        String studentId,
        String role,
        boolean staffApproved,
        LocalDateTime joinedAt,
        LocalDateTime suspendedUntil,
        boolean schoolEmailVerified,
        String staffDepartment) {}
