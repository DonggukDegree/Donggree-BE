package com.donggree.global.logging;

import jakarta.servlet.http.HttpServletRequest;
import java.sql.SQLException;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import org.slf4j.LoggerFactory;
import org.slf4j.spi.LoggingEventBuilder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;

/** 요청 원인 추적용 로그. 외부 입력·예외 메시지·본문 대신 코드, 예외 종류, 코드 위치만 기록한다. */
@org.springframework.modulith.NamedInterface("diagnostics")
public final class RequestDiagnostics {
    static final String FAILURE = RequestDiagnostics.class.getName() + ".failure";
    private static final String STAGE = RequestDiagnostics.class.getName() + ".stage";
    private static final String PDF_METADATA = RequestDiagnostics.class.getName() + ".pdfMissingFields";
    static final String LOGGED = RequestDiagnostics.class.getName() + ".logged";
    public static final String AUTH_REASON = RequestDiagnostics.class.getName() + ".authReason";
    private static final org.slf4j.Logger LOG = LoggerFactory.getLogger(RequestDiagnostics.class);

    private RequestDiagnostics() {}

    public record Failure(String code, String stage, String reason, Throwable cause) {}

    private record PdfMissingFields(long memberId, List<String> fields) {}

    /** 값이 없는 고정 항목명과 인증 컨텍스트의 앱 회원 번호만 요청 실패 로그에 남긴다. */
    public static void pdfMissingFields(long memberId, List<String> fields) {
        HttpServletRequest request = currentRequest();
        if (request != null) request.setAttribute(PDF_METADATA, new PdfMissingFields(memberId, List.copyOf(fields)));
    }

    /** 이메일 요청의 제한 초과를 같은 회원·수신 대상과 연결한다. 원문 식별자는 받지 않는다. */
    public static void emailAttempt(String actorKey, String recipientKey) {
        HttpServletRequest request = currentRequest();
        if (request == null) return;
        if (actorKey != null && actorKey.matches("[a-f0-9]{64}")) request.setAttribute("actor_key", actorKey);
        if (recipientKey != null && recipientKey.matches("[a-f0-9]{64}"))
            request.setAttribute("recipient_key", recipientKey);
    }

    /** 비동기 작업 실패에서도 예외 메시지 없이 종류와 코드 위치만 기록한다. */
    public static void backgroundFailure(String stage, Throwable cause) {
        backgroundFailure(stage, cause, -1, -1);
    }

    /** 여러 건을 처리하는 작업의 일부 실패. 실패·전체 건수와 첫 실패 원인만 남긴다. */
    public static void backgroundFailure(String stage, Throwable cause, int failedCount, int totalCount) {
        try {
            var event = LOG.atError().addKeyValue("event", "background_failure").addKeyValue("stage", stage);
            if (failedCount >= 0) event.addKeyValue("failed_count", failedCount).addKeyValue("total_count", totalCount);
            exceptionFields(event, cause);
            event.log("백그라운드 작업 실패");
        } catch (RuntimeException ignored) {
            // 관측 실패로 작업 처리를 중단하지 않는다.
        }
    }

    /** reason은 서버가 정의한 설명만 전달한다. 예외 메시지나 사용자 입력을 전달하지 않는다. */
    public static void failure(HttpServletRequest request, String code, String stage, String reason, Throwable cause) {
        Object currentStage = request.getAttribute(STAGE);
        String failureStage = "application".equals(stage) && currentStage instanceof String step ? step : stage;
        request.setAttribute(FAILURE, new Failure(code, failureStage, reason, cause));
    }

    /** 현재 요청의 처리 단계. 고정된 서버 내부 코드만 사용한다. */
    public static void stage(String stage) {
        HttpServletRequest request = currentRequest();
        if (request != null) request.setAttribute(STAGE, stage);
    }

    /** 트랜잭션이 커밋된 뒤 응답 생성·전송과 독립적으로 기록한다. */
    public static void uploadCommitted() {
        uploadLifecycle("committed", 0, 0);
    }

    static void uploadLifecycle(String phase, int status, long durationMs) {
        try {
            LOG.atInfo()
                    .addKeyValue("event", "pdf_upload_" + phase)
                    .addKeyValue("endpoint", "/api/users/me/reports")
                    .addKeyValue("http_status", status)
                    .addKeyValue("duration_ms", durationMs)
                    .log("성적표 업로드 요청");
        } catch (RuntimeException ignored) {
            // 관측 실패로 업로드를 중단하지 않는다.
        }
    }

    public static void authenticationFailure(Throwable cause) {
        HttpServletRequest request = currentRequest();
        if (request != null) {
            request.setAttribute(
                    AUTH_REASON,
                    cause instanceof io.jsonwebtoken.ExpiredJwtException ? "TOKEN_EXPIRED" : "TOKEN_INVALID");
        }
    }

    /** 정상 응답으로 대체한 데이터 해석 실패도 남긴다. 같은 요청·단계의 반복은 한 번으로 제한한다. */
    public static void fallback(String stage, Throwable cause) {
        HttpServletRequest request = currentRequest();
        String key = RequestDiagnostics.class.getName() + ".fallback." + stage;
        if (request != null) {
            if (request.getAttribute(key) != null) return;
            request.setAttribute(key, true);
        }
        try {
            LoggingEventBuilder event = LOG.atWarn()
                    .addKeyValue("event", "data_fallback")
                    .addKeyValue("code", "DATA_FALLBACK")
                    .addKeyValue("stage", stage)
                    .addKeyValue("reason", "데이터 해석 실패로 기본값 사용")
                    .addKeyValue("endpoint", endpoint(request));
            exceptionFields(event, cause);
            event.log("데이터 해석 실패: 기본값 대체");
        } catch (RuntimeException ignored) {
            // 로깅 장애로 기존 응답 처리를 바꾸지 않는다.
        }
    }

    static void log(
            HttpServletRequest request,
            int status,
            long durationMs,
            Failure failure,
            boolean escaped,
            boolean committed) {
        LoggingEventBuilder event = (status >= 500 || escaped ? LOG.atError() : LOG.atWarn())
                .addKeyValue("event", "request_failure")
                .addKeyValue("endpoint", endpoint(request))
                .addKeyValue("http_status", status)
                .addKeyValue("duration_ms", durationMs)
                .addKeyValue("exception_escaped", escaped)
                .addKeyValue("response_committed", committed)
                .addKeyValue("code", failure.code())
                .addKeyValue("stage", failure.stage())
                .addKeyValue("reason", failure.reason());
        if ("TRANSCRIPT400_1".equals(failure.code())
                && request.getAttribute(PDF_METADATA) instanceof PdfMissingFields pdf) {
            event.addKeyValue("member_id", pdf.memberId()).addKeyValue("pdf_missing_fields", pdf.fields());
        }
        Object auth = request.getAttribute(AUTH_REASON);
        if (auth != null) event.addKeyValue("auth_reason", auth);
        for (String key : new String[] {"actor_key", "recipient_key"}) {
            if (request.getAttribute(key) instanceof String value && value.matches("[a-f0-9]{64}"))
                event.addKeyValue(key, value);
        }
        exceptionFields(event, failure.cause());
        event.log("요청 처리 실패");
    }

    /** 매핑된 경로의 {id}는 유지하고 쿼리·임의 URL·실제 식별자 값은 기록하지 않는다. */
    static String endpoint(HttpServletRequest request) {
        if (request == null) return "BACKGROUND";
        Object template = request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
        if (template != null && !template.toString().equals("/**")) return template.toString();
        if (isPdfUpload(request)) return "/api/users/me/reports";
        String path = request.getRequestURI().substring(request.getContextPath().length());
        if (Set.of(
                        "/oauth/callback/google",
                        "/oauth/callback/naver",
                        "/oauth2/authorization/google",
                        "/oauth2/authorization/naver",
                        "/oauth/callback/kakao",
                        "/oauth2/authorization/kakao",
                        "/auth/refresh",
                        "/auth/logout")
                .contains(path)) return path;
        if (path.equals("/api/admin") || path.startsWith("/api/admin/")) return "/api/admin/**";
        if (path.equals("/actuator") || path.startsWith("/actuator/")) return "/actuator/**";
        if (path.equals("/api") || path.startsWith("/api/")) return "/api/**";
        return "UNMATCHED";
    }

    static boolean isPdfUpload(HttpServletRequest request) {
        return "PUT".equals(request.getMethod())
                && request.getRequestURI().equals(request.getContextPath() + "/api/users/me/reports");
    }

    private static HttpServletRequest currentRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs
                ? attrs.getRequest()
                : null;
    }

    /** 공용 구조화 로그에 원문 메시지를 제외한 진단 필드만 추가한다. */
    public static void exceptionFields(LoggingEventBuilder event, Throwable cause) {
        if (cause == null) return;
        event.addKeyValue("exception_type", cause.getClass().getName());
        StringBuilder stack = new StringBuilder();
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = cause;
        Throwable root = cause;
        String sqlState = null;
        int sqlError = 0;
        software.amazon.awssdk.awscore.exception.AwsServiceException aws = null;
        boolean storageConnection = false;
        boolean framesTruncated = false;
        // 예외 메시지에는 SQL 값·PDF 원문·토큰이 들어갈 수 있어 절대 직렬화하지 않는다.
        for (int depth = 0; current != null && depth < 16 && visited.add(current); depth++) {
            root = current;
            if (depth > 0) stack.append("Caused by: ");
            stack.append(current.getClass().getName()).append('\n');
            StackTraceElement[] frames = current.getStackTrace();
            for (int i = 0; i < Math.min(frames.length, 80); i++)
                stack.append("  at ").append(frames[i]).append('\n');
            if (frames.length > 80) {
                framesTruncated = true;
                stack.append("  ... 추가 프레임 생략\n");
            }
            if (current instanceof SQLException sql
                    && sql.getSQLState() != null
                    && sql.getSQLState().matches("[A-Z0-9]{5}")) {
                sqlState = sql.getSQLState();
                sqlError = sql.getErrorCode();
            }
            if (aws == null
                    && current instanceof software.amazon.awssdk.awscore.exception.AwsServiceException service) {
                aws = service;
            } else if (current instanceof software.amazon.awssdk.core.exception.SdkClientException) {
                storageConnection = true;
            }
            if (current instanceof com.fasterxml.jackson.core.JsonProcessingException json
                    && json.getLocation() != null) {
                event.addKeyValue("json_line", json.getLocation().getLineNr());
                event.addKeyValue("json_column", json.getLocation().getColumnNr());
            }
            if (current instanceof org.springframework.web.bind.MethodArgumentNotValidException validation) {
                event.addKeyValue(
                        "validation_fields",
                        validation.getBindingResult().getFieldErrors().stream()
                                .map(error -> error.getField().replaceAll("\\[[^\\]]*\\]", "[]"))
                                .filter(field -> field.length() <= 100 && field.matches("[A-Za-z0-9_.\\[\\]]+"))
                                .distinct()
                                .limit(20)
                                .toList());
            }
            current = current.getCause();
        }
        event.addKeyValue("root_exception_type", root.getClass().getName());
        if (sqlState != null) {
            event.addKeyValue("sql_state", sqlState);
            event.addKeyValue("sql_error_code", sqlError);
            event.addKeyValue(
                    "cause_summary",
                    switch (sqlState) {
                        case "23505" -> "고유값 중복으로 DB 저장 거절";
                        case "23503" -> "참조 대상 부재 또는 참조 중인 데이터 변경";
                        case "23502" -> "DB 필수값 누락";
                        case "23514" -> "DB 값 검증 조건 위반";
                        case "40001" -> "동시 변경으로 트랜잭션 충돌";
                        case "40P01" -> "DB 트랜잭션 교착 상태";
                        default -> sqlState.startsWith("08") ? "DB 연결 오류" : "SQL 상태 코드 확인 필요";
                    });
        }
        if (aws != null) awsFields(event, aws, sqlState == null);
        else if (storageConnection && sqlState == null)
            event.addKeyValue("cause_summary", "외부 저장소 연결 실패(네트워크·엔드포인트·시간 초과 확인)");
        // Loki의 행 크기 제한을 넘지 않도록 진단 스택의 크기를 제한한다.
        event.addKeyValue("stack_truncated", framesTruncated || stack.length() > 24000 || current != null);
        event.addKeyValue(
                "stack_trace", stack.length() > 24000 ? stack.substring(0, 24000) + "\n... 생략" : stack.toString());
    }

    /** R2(S3 호환) 거절 원인. 오류 코드·요청 ID는 형식을 확인한 값만 남기고, 버킷·키·자격증명은 남기지 않는다. */
    private static void awsFields(
            LoggingEventBuilder event,
            software.amazon.awssdk.awscore.exception.AwsServiceException aws,
            boolean summarize) {
        event.addKeyValue("aws_status", aws.statusCode());
        String errorCode =
                aws.awsErrorDetails() == null ? null : aws.awsErrorDetails().errorCode();
        if (errorCode != null && errorCode.matches("[A-Za-z0-9.]{1,64}"))
            event.addKeyValue("aws_error_code", errorCode);
        else errorCode = null;
        String requestId = aws.requestId();
        if (requestId != null && requestId.matches("[A-Za-z0-9-]{1,128}"))
            event.addKeyValue("aws_request_id", requestId);
        if (!summarize) return;
        event.addKeyValue(
                "cause_summary",
                switch (errorCode == null ? "" : errorCode) {
                    case "AccessDenied" -> "저장소 권한 거절(R2 토큰 권한·적용 버킷·R2_BUCKET 이름 확인)";
                    case "NoSuchBucket" -> "저장소 버킷 없음(R2_BUCKET 이름 확인)";
                    case "InvalidAccessKeyId",
                            "SignatureDoesNotMatch",
                            "Unauthorized" -> "저장소 인증 실패(R2 접근 키·비밀 키·엔드포인트 확인)";
                    case "SlowDown", "ServiceUnavailable", "InternalError" -> "저장소 일시 장애(잠시 후 재시도)";
                    default -> aws.statusCode() >= 500 ? "저장소 서버 오류" : "저장소 요청 거절(aws_error_code 확인)";
                });
    }
}
