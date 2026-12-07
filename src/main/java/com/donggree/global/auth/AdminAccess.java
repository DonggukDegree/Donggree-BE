package com.donggree.global.auth;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

/**
 * 관리자 화면 API 중 승인된 교직원에게도 연 기능의 접근 판정.
 * 전체 관리자(SUPER_ADMIN, 과도기 ADMIN 토큰)는 항상 허용하고, 교직원(STAFF 토큰)은 관리자 승인을 받았을 때만 허용한다.
 * 교직원에게 연 기능은 과목·졸업 요건 조회, FAQ 작성·수정, PDF 리포트 테스트뿐이며, 경로 목록은 SecurityConfig가 정한다.
 * 승인 여부는 토큰이 아니라 DB의 회원 상태로 매 요청 확인한다(승인 직후 다시 로그인하지 않아도 반영).
 * SecurityConfig의 경로 인가와 컨트롤러의 {@code @PreAuthorize("@adminAccess.allowsStaff(authentication)")}가 함께 쓴다.
 */
public class AdminAccess {

    private static final String ADMIN_AUTHORITY = "ROLE_ADMIN";
    private static final String STAFF_AUTHORITY = "ROLE_STAFF";

    private final RoleHierarchy roleHierarchy;
    private final ObjectProvider<MemberAccessGuard> accessGuard;

    public AdminAccess(RoleHierarchy roleHierarchy, ObjectProvider<MemberAccessGuard> accessGuard) {
        this.roleHierarchy = roleHierarchy;
        this.accessGuard = accessGuard;
    }

    /** 전체 관리자이거나 승인된 교직원이면 true. */
    public boolean allowsStaff(Authentication authentication) {
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }
        var authorities = roleHierarchy.getReachableGrantedAuthorities(authentication.getAuthorities()).stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
        if (authorities.contains(ADMIN_AUTHORITY)) {
            return true;
        }
        if (!authorities.contains(STAFF_AUTHORITY) || !(authentication.getPrincipal() instanceof Long memberId)) {
            return false;
        }
        MemberAccessGuard guard = accessGuard.getIfAvailable();
        return guard != null && guard.isApprovedStaff(memberId);
    }
}
