package com.donggree.global.handler;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralErrorCode;
import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.logging.RequestDiagnostics;
import jakarta.servlet.http.HttpServletRequest;
import java.util.HashMap;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestCookieException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GeneralExceptionAdvice {

    // 애플리케이션에서 발생하는 커스텀 예외를 처리
    @ExceptionHandler(GeneralException.class)
    public ResponseEntity<ApiResponse<Object>> handleException(GeneralException ex, HttpServletRequest request) {
        RequestDiagnostics.failure(
                request, ex.getCode().getCode(), ex.getStage(), ex.getCode().getMessage(), ex);
        return ResponseEntity.status(ex.getCode().getStatus())
                .body(ApiResponse.onFailure(ex.getCode(), ex.getResult()));
    }

    // 컨트롤러 메서드에서 @Valid 어노테이션을 사용하여 DTO의 유효성 검사를 수행
    @ExceptionHandler(MethodArgumentNotValidException.class)
    protected ResponseEntity<ApiResponse<Map<String, String>>> handleMethodArgumentNotValidException(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        // 검사에 실패한 필드와 그에 대한 메시지를 저장하는 Map
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult()
                .getFieldErrors()
                .forEach(error -> errors.put(error.getField(), error.getDefaultMessage()));

        GeneralErrorCode code = GeneralErrorCode.VALID_FAIL;
        RequestDiagnostics.failure(request, code.getCode(), "validation", code.getMessage(), ex);
        ApiResponse<Map<String, String>> errorResponse = ApiResponse.onFailure(code, errors);

        // 에러 코드, 메시지와 함께 errors를 반환
        return ResponseEntity.status(code.getStatus()).body(errorResponse);
    }

    // 잘못된 요청으로 인한 클라이언트 오류는 400으로 응답한다.
    // - MethodArgumentTypeMismatchException: 쿼리 파라미터 타입 변환 실패 (예: courseType에 enum에 없는 값)
    // - MissingServletRequestParameterException: 필수 쿼리 파라미터 누락
    // - MissingRequestCookieException: 필수 쿠키 누락 (예: /auth/refresh 호출 시 refreshToken 쿠키 없음)
    // - HttpMessageNotReadableException: 요청 본문 누락 또는 JSON 형식 오류
    // 이전에는 이들이 미처리 예외로 빠져 500으로 응답되던 문제를 바로잡는다.
    // 입력값을 포함할 수 있는 원문 메시지 대신 원인 종류와 코드 위치를 공통 필터에서 기록한다.
    @ExceptionHandler({
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        MissingServletRequestPartException.class,
        MaxUploadSizeExceededException.class,
        MissingRequestCookieException.class,
        HttpMessageNotReadableException.class
    })
    public ResponseEntity<ApiResponse<Void>> handleBadRequest(Exception ex, HttpServletRequest request) {

        GeneralErrorCode code = GeneralErrorCode.BAD_REQUEST;
        RequestDiagnostics.failure(request, code.getCode(), "request_binding", code.getMessage(), ex);
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.onFailure(code));
    }

    // 지원하지 않는 HTTP 메서드로 요청한 경우 405로 응답한다. (이전에는 500으로 빠지던 문제 수정)
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiResponse<Void>> handleMethodNotSupported(
            HttpRequestMethodNotSupportedException ex, HttpServletRequest request) {

        GeneralErrorCode code = GeneralErrorCode.METHOD_NOT_ALLOWED;
        RequestDiagnostics.failure(request, code.getCode(), "routing", code.getMessage(), ex);
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.onFailure(code));
    }

    // 매핑되지 않은 경로(봇의 임의 경로 탐색, 정적 파일 요청 등)는 404로 응답한다. (이전에는 500으로 빠져 서버 오류로 집계되던 문제 수정)
    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    public ResponseEntity<ApiResponse<Void>> handleNotFound(Exception ex, HttpServletRequest request) {

        GeneralErrorCode code = GeneralErrorCode.NOT_FOUND;
        RequestDiagnostics.failure(request, code.getCode(), "routing", code.getMessage(), ex);
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.onFailure(code));
    }

    // 그 외의 정의되지 않은 모든 예외 처리 (스택 트레이스를 로그에 기록)
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleException(Exception ex, HttpServletRequest request) {

        GeneralErrorCode code = GeneralErrorCode.INTERNAL_SERVER_ERROR;
        RequestDiagnostics.failure(request, code.getCode(), "application", code.getMessage(), ex);
        return ResponseEntity.status(code.getStatus()).body(ApiResponse.onFailure(code));
    }
}
