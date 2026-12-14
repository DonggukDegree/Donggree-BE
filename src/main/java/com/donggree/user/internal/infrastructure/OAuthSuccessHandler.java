package com.donggree.user.internal.infrastructure;

import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.global.auth.MemberAccessGuard;
import com.donggree.global.metrics.OperationMetricsContext;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.MemberRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * OAuth2 인증 성공 후 서버 세션을 만들고 프론트엔드 콜백으로 리다이렉트한다.
 * 리프레시 토큰은 HttpOnly 쿠키로 전달하며, 콜백에서는 기존 갱신 API로 액세스 토큰을 받는다.
 */
@Component
@RequiredArgsConstructor
public class OAuthSuccessHandler implements AuthenticationSuccessHandler {

    private final JwtTokenProvider jwtTokenProvider;
    private final MemberRepository memberRepository;
    private final MemberAccessGuard accessGuard;

    @Value("${app.frontend-redirect-url}")
    private String frontendRedirectUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        OAuthMember oAuthMember = (OAuthMember) authentication.getPrincipal();
        Member member = oAuthMember.getMember();
        Long memberId = member.getId();

        // 정지 회원은 토큰을 발급하지 않고, 안내에 필요한 정지 종료 시각·일수·사유 구분만 프론트에 넘긴다.
        var restriction = accessGuard.findRestriction(memberId);
        if (restriction.isPresent()) {
            String suspendedUrl = UriComponentsBuilder.fromUriString(frontendRedirectUrl)
                    .queryParam(
                            "suspendedUntil", restriction.get().suspendedUntil().toString())
                    .queryParam("suspensionDays", restriction.get().days())
                    .queryParam("suspensionByReport", restriction.get().byReport())
                    .build()
                    .encode()
                    .toUriString();
            response.sendRedirect(suspendedUrl);
            request.setAttribute(OperationMetricsContext.CODE, "MEMBER_SUSPENDED");
            request.setAttribute(OperationMetricsContext.OUTCOME, "failure");
            return;
        }

        String refreshToken = jwtTokenProvider.generateRefreshToken(memberId);

        // 브라우저가 곧바로 갱신할 수 있도록 리포지토리 저장 트랜잭션이 끝난 뒤 리다이렉트한다.
        member.updateRefreshToken(refreshToken);
        memberRepository.save(member);

        // 리프레시 토큰을 HttpOnly 쿠키로 설정 (HTTPS 환경에서 Secure 플래그 자동 적용)
        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
                .path("/")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(jwtTokenProvider.getRefreshExpirationSeconds())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());

        String redirectUrl = UriComponentsBuilder.fromUriString(frontendRedirectUrl)
                .queryParam("login", "success")
                .build()
                .toUriString();

        response.sendRedirect(redirectUrl);
        request.setAttribute(OperationMetricsContext.CODE, "LOGIN_SUCCESS");
        request.setAttribute(OperationMetricsContext.OUTCOME, "success");
        request.setAttribute(
                OperationMetricsContext.ACTOR, member.getRole().name().equals("STUDENT") ? "student" : "admin");
    }
}
