package com.donggree.global.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.web.filter.OncePerRequestFilter;

/** 보안 필터 밖에서 요청 ID를 발급하고, 응답 완료 시 실패를 한 번만 기록한다. 관리자 오류도 포함한다. */
public class RequestLoggingFilter extends OncePerRequestFilter {
    public static final String REQUEST_ID = RequestLoggingFilter.class.getName() + ".requestId";

    private static final Pattern UPLOAD_ATTEMPT_ID =
            Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}");

    private static final Pattern CLOUDFLARE_RAY_ID = Pattern.compile("[0-9a-f]{16}-[A-Z]{3}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Map<String, String> previous = MDC.getCopyOfContextMap();
        String requestId = UUID.randomUUID().toString();
        request.setAttribute(REQUEST_ID, requestId);
        response.setHeader("X-Request-ID", requestId);
        MDC.put("request_id", requestId);
        String rayId = request.getHeader("CF-Ray");
        if (rayId != null && CLOUDFLARE_RAY_ID.matcher(rayId).matches()) MDC.put("cloudflare_ray_id", rayId);
        String method = request.getMethod();
        MDC.put(
                "http_method",
                Set.of("GET", "POST", "PUT", "PATCH", "DELETE", "HEAD", "OPTIONS")
                                .contains(method)
                        ? method
                        : "OTHER");
        long start = System.nanoTime();
        boolean pdfUpload = RequestDiagnostics.isPdfUpload(request);
        if (pdfUpload) {
            String attemptId = request.getHeader("X-Upload-Attempt-ID");
            if (attemptId != null && UPLOAD_ATTEMPT_ID.matcher(attemptId).matches()) {
                MDC.put("upload_attempt_id", attemptId);
            }
            RequestDiagnostics.uploadLifecycle("received", 0, 0);
        }
        boolean escaped = false;
        try {
            chain.doFilter(request, response);
        } catch (IOException | ServletException | RuntimeException ex) {
            escaped = true;
            RequestDiagnostics.failure(request, "UNHANDLED_ERROR", "request", "요청 처리 중 미처리 예외", ex);
            throw ex;
        } finally {
            try {
                Object detail = request.getAttribute(RequestDiagnostics.FAILURE);
                int status = response.getStatus();
                // 미처리 예외로 서블릿의 오류 디스패치가 남았다면 초기 상태(200)를 기록하지 않는다.
                if (escaped && !response.isCommitted() && status < 400) status = 500;
                long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
                if ((detail instanceof RequestDiagnostics.Failure || status >= 400)
                        && request.getAttribute(RequestDiagnostics.LOGGED) == null) {
                    request.setAttribute(RequestDiagnostics.LOGGED, true);
                    RequestDiagnostics.Failure failure = detail instanceof RequestDiagnostics.Failure known
                            ? known
                            : new RequestDiagnostics.Failure("HTTP_" + status, "response", "오류 HTTP 응답", null);
                    RequestDiagnostics.log(request, status, durationMs, failure, escaped, response.isCommitted());
                } else if (pdfUpload && !escaped && status >= 200 && status < 300) {
                    RequestDiagnostics.uploadLifecycle("completed", status, durationMs);
                }
            } catch (RuntimeException ignored) {
                // 로그 출력 실패가 서비스 응답·원본 예외를 덮지 않도록 한다.
            } finally {
                if (previous == null) MDC.clear();
                else MDC.setContextMap(previous);
            }
        }
    }
}
