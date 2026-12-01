package com.donggree.user.internal.application.event;

/**
 * 교직원으로 가입(온보딩)하거나 외부인에서 교직원으로 바꿔 관리자 승인을 기다리게 된 사실.
 * 커밋 뒤 운영 알림에 쓰며, 이름·학번 같은 개인정보는 담지 않는다.
 *
 * @param memberId 승인 대기 회원 ID
 * @param nickname 관리자 화면에서 찾기 위한 닉네임
 */
public record StaffApprovalRequestedEvent(Long memberId, String nickname) {}
