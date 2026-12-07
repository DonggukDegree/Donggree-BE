package com.donggree.club.internal.application.event;

import com.donggree.club.internal.domain.enums.ClubRequestType;

/**
 * 회원이 관리자 승인이 필요한 동아리 요청(신규 등록·정보 수정·모집)을 보낸 사실. 커밋 뒤 운영 알림에 쓴다.
 * 요청자 회원 ID·동아리와의 관계·연락처 같은 개인정보는 담지 않는다.
 *
 * @param requestId 요청 ID
 * @param type      요청 종류
 * @param clubName  요청 대상 동아리 이름(신규 등록은 요청한 이름)
 */
public record ClubRequestSubmittedEvent(Long requestId, ClubRequestType type, String clubName) {}
