package com.donggree.user.internal.infrastructure;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.global.auth.MemberAccessGuard;
import com.donggree.global.metrics.OperationMetricsContext;
import com.donggree.user.internal.application.SocialAccountService;
import com.donggree.user.internal.domain.Member;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.SocialProvider;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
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
    private final MemberAccessGuard accessGuard;
    private final SocialAccountService social;

    @Value("${app.frontend-redirect-url}")
    private String frontendRedirectUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        boolean linking = request.getAttribute(SocialFlow.KEY) != null;
        try {
            OAuth2AuthenticationToken oauth = (OAuth2AuthenticationToken) authentication;
            SocialIdentity identity = identity(oauth);
            if (linking) {
                var session = request.getSession();
                var flow = SocialFlow.current(session);
                if (!flow.version().toString().equals(request.getAttribute(SocialFlow.KEY))) throw SocialFlow.invalid();
                SocialFlow.take(session, flow.version());
                Long owner = flow.proof() == null ? social.verifiedOwner(identity, flow.owner()) : flow.owner();
                var next = flow.authenticated(identity, owner);
                next.save(session);
                if (next.ready()) response.sendRedirect(frontendRedirectUrl + "?social=confirm");
                // 네이버 인증을 앞선 제공자의 리다이렉트에서 분리해 동그리 페이지에서 시작한다.
                else if (next.awaitingNaverLink()) response.sendRedirect(frontendRedirectUrl + "?social=continue");
                else
                    response.sendRedirect(request.getContextPath() + "/oauth2/authorization/"
                            + next.next().key() + "?social=1");
                return;
            }
            var found = social.login(identity);
            if (found.isEmpty()) {
                request.setAttribute(OperationMetricsContext.SOCIAL_OPERATION, "signup_pending");
                request.setAttribute(
                        OperationMetricsContext.PROVIDER, identity.provider().key());
                request.setAttribute(OperationMetricsContext.CODE, "SIGNUP_PENDING");
                SocialFlow.signup(identity).save(request.getSession());
                response.sendRedirect(frontendRedirectUrl + "?social=signup");
                return;
            }
            login(request, response, found.get(), identity);
        } catch (GeneralException | IllegalArgumentException failure) {
            request.setAttribute(OperationMetricsContext.CODE, "LOGIN_FAILURE");
            request.setAttribute(OperationMetricsContext.OUTCOME, "failure");
            response.sendRedirect(frontendRedirectUrl
                    + (linking ? "?error=social_failed" : "?error=login_failed")
                    + OAuthFailureHandler.methodSuffix(request));
        }
    }

    static SocialIdentity identity(OAuth2AuthenticationToken oauth) {
        var user = oauth.getPrincipal();
        var provider =
                SocialProvider.valueOf(oauth.getAuthorizedClientRegistrationId().toUpperCase(java.util.Locale.ROOT));
        if (provider == SocialProvider.GOOGLE) {
            if (!(user instanceof OidcUser oidc)) throw SocialFlow.invalid();
            return new SocialIdentity(provider, oidc.getIdToken().getSubject(), null);
        }
        Object id = user.getAttribute("id");
        Object info = user.getAttribute("kakao_account");
        String email =
                info instanceof Map<?, ?> account && account.get("email") instanceof String address ? address : null;
        return new SocialIdentity(provider, id == null ? null : id.toString(), email);
    }

    private void login(HttpServletRequest request, HttpServletResponse response, Member member, SocialIdentity identity)
            throws IOException {
        Long memberId = member.getId();
        var provider = identity.provider();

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
            response.sendRedirect(suspendedUrl + "&method=" + provider.key());
            request.setAttribute(OperationMetricsContext.CODE, "MEMBER_SUSPENDED");
            request.setAttribute(OperationMetricsContext.OUTCOME, "failure");
            return;
        }

        issue(request, response, member, identity);
        response.sendRedirect(frontendRedirectUrl + "?login=success"
                + (provider == SocialProvider.KAKAO ? "" : "&method=" + provider.key()));
        request.setAttribute(OperationMetricsContext.CODE, "LOGIN_SUCCESS");
        request.setAttribute(OperationMetricsContext.OUTCOME, "success");
        request.setAttribute(
                OperationMetricsContext.ACTOR,
                member.getRole() == com.donggree.user.internal.domain.enums.Role.SUPER_ADMIN
                        ? "admin"
                        : member.getRole().name().toLowerCase(java.util.Locale.ROOT));
    }

    public void issue(HttpServletRequest request, HttpServletResponse response, Member member, SocialIdentity proof) {
        String refreshToken = jwtTokenProvider.generateRefreshToken(member.getId());

        // 브라우저가 곧바로 갱신할 수 있도록 리포지토리 저장 트랜잭션이 끝난 뒤 리다이렉트한다.
        social.saveSession(member.getId(), proof, refreshToken);

        // 리프레시 토큰을 HttpOnly 쿠키로 설정 (HTTPS 환경에서 Secure 플래그 자동 적용)
        ResponseCookie cookie = ResponseCookie.from("refreshToken", refreshToken)
                .path("/")
                .httpOnly(true)
                .secure(request.isSecure())
                .sameSite("Lax")
                .maxAge(jwtTokenProvider.getRefreshExpirationSeconds())
                .build();
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
    }
}
