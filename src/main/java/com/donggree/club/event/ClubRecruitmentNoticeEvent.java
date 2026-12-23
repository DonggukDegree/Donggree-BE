package com.donggree.club.event;

/**
 * 회원이 찜한 동아리의 모집이 오늘 시작하거나 내일 끝난다. 알림 모듈이 받는다.
 * 이벤트 저장 칸이 255자라 회원 목록을 담지 않고 회원마다 하나씩 발행한다.
 *
 * @param closing 내일 끝나면 true, 오늘 시작하면 false
 */
public record ClubRecruitmentNoticeEvent(
        Long memberId, Long clubId, Long recruitmentId, String clubName, boolean closing) {}
