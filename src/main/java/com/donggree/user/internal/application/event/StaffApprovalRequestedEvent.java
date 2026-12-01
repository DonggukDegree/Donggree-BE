package com.donggree.user.internal.application.event;

/**
 * 교직원으로 가입(온보딩)하거나 외부인에서 교직원으로 바꿔 관리자 승인을 기다리게 된 사실.
 * 커밋 뒤 운영 알림에 쓰며, 온보딩 직후 닉네임이 실명과 같을 수 있어 회원 ID만 담는다.
 *
 * @param memberId 승인 대기 회원 ID
 */
public record StaffApprovalRequestedEvent(Long memberId) {}
