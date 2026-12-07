package com.donggree.global.auth;

import java.util.Optional;

/**
 * 인증된 회원의 이용 제한(정지) 여부와 관리자 화면 접근 자격을 확인하는 포트. global은 다른 모듈에 의존하지 않으므로
 * 구현은 user 모듈이 맡고, JWT 필터·로그인·토큰 재발급이 이 포트로 차단 여부를, 관리자 경로 인가가 교직원 승인 여부를 묻는다.
 */
@org.springframework.modulith.NamedInterface("auth")
public interface MemberAccessGuard {

    /** 지금 정지 중이면 제한 내용을, 아니면 빈 값을 돌려준다. */
    Optional<AccessRestriction> findRestriction(Long memberId);

    /** 관리자가 승인한 교직원인지. 승인은 토큰이 아니라 DB의 회원 상태로 확인한다. 없는·탈퇴한 회원은 false다. */
    boolean isApprovedStaff(Long memberId);
}
