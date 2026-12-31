package com.donggree.global.metrics;

import static com.donggree.global.metrics.OperationMetricsContext.ACTOR;
import static com.donggree.global.metrics.OperationMetricsContext.CODE;
import static com.donggree.global.metrics.OperationMetricsContext.OUTCOME;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.concurrent.TimeUnit;
import lombok.RequiredArgsConstructor;
import org.springframework.web.filter.OncePerRequestFilter;

/** 사용자 수가 아닌 서버 처리 횟수·시간. 보안 필터와 트랜잭션 완료까지 포함한다. */
@RequiredArgsConstructor
public class OperationMetricsFilter extends OncePerRequestFilter {
    private final MeterRegistry registry;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return operation(request) == null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long start = System.nanoTime();
        boolean failed = false;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            failed = true;
            throw ex;
        } finally {
            // 모니터링 장애가 로그인·성적표 저장 응답을 바꾸면 안 된다.
            try {
                String code = failed ? "UNHANDLED_ERROR" : code(request, response);
                String outcome =
                        failed || response.getStatus() >= 400 || "failure".equals(request.getAttribute(OUTCOME))
                                ? "failure"
                                : "success";
                String actor = request.getAttribute(ACTOR) instanceof String value
                                && java.util.Set.of("student", "admin", "staff", "external")
                                        .contains(value)
                        ? value
                        : "unknown";
                String provider = request.getAttribute(OperationMetricsContext.PROVIDER) instanceof String p
                                && java.util.Set.of("kakao", "google", "naver").contains(p)
                        ? p
                        : "none";
                Timer.builder("donggree.operation")
                        .description("서버 업무 처리 횟수와 시간; 실제 사용자 수가 아님")
                        .tag(
                                "provider",
                                operation(request).equals("login")
                                        ? request.getRequestURI()
                                                .substring(
                                                        request.getRequestURI().lastIndexOf('/') + 1)
                                        : provider)
                        .tags(
                                "operation",
                                request.getAttribute(OperationMetricsContext.REAUTH) != null
                                        ? "social_reauth"
                                        : operation(request),
                                "outcome",
                                outcome,
                                "code",
                                code,
                                "http_status",
                                String.valueOf(response.getStatus()),
                                "actor",
                                actor)
                        .register(registry)
                        .record(System.nanoTime() - start, TimeUnit.NANOSECONDS);
            } catch (RuntimeException ignored) {
                // 외부 측정 시스템 실패는 업무 실패로 취급하지 않는다.
            }
        }
    }

    private static String code(HttpServletRequest request, HttpServletResponse response) {
        Object code = request.getAttribute(CODE);
        if (code instanceof String value
                && value.matches(
                        "(?:COMMON|USER|TRANSCRIPT|GRADUATION|EMAIL|AUTH)[0-9]{3}_[0-9]{1,2}|LOGIN_SUCCESS|LOGIN_FAILURE|MEMBER_SUSPENDED|SIGNUP_PENDING"))
            return value;
        return response.getStatus() >= 400 ? "HTTP_ERROR" : "OK";
    }

    static String operation(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (request.getAttribute(OperationMetricsContext.SOCIAL_OPERATION) instanceof String name
                && java.util.Set.of("signup_pending", "social_link", "social_unlink")
                        .contains(name)) return name;
        if ("GET".equals(request.getMethod()) && path.matches("/oauth/callback/(kakao|google|naver)")) return "login";
        if ("POST".equals(request.getMethod()) && "/auth/social/signup".equals(path)) return "social_signup";
        if ("POST".equals(request.getMethod()) && "/auth/social/confirm".equals(path)) return "social_confirm";
        if ("PUT".equals(request.getMethod()) && "/api/users/me/reports".equals(path)) return "pdf_upload";
        if ("GET".equals(request.getMethod()) && "/api/reports/summary".equals(path)) return "report_summary";
        if ("POST".equals(request.getMethod()) && "/api/users/me/school-email-verification/codes".equals(path))
            return "email_request";
        if ("POST".equals(request.getMethod()) && "/api/users/me/school-email-verification/confirm".equals(path))
            return "email_verify";
        return null;
    }
}
