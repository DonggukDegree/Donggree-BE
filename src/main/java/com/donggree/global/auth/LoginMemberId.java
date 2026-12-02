package com.donggree.global.auth;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 메서드 파라미터에 사용하여 로그인한 회원의 ID를 주입받는다.
 * SecurityContext의 Authentication principal에서 memberId를 추출한다.
 *
 * <pre>
 * {@code @PostMapping("/logout")
 * public ApiResponse<Void> logout(@LoginMemberId Long memberId) { ... }}
 * </pre>
 *
 * <p>비로그인에게도 공개한 API는 {@code @LoginMemberId(required = false)}로 받으며, 로그인하지 않았으면 null이 들어온다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
@org.springframework.modulith.NamedInterface("auth")
public @interface LoginMemberId {

    /** false면 로그인하지 않은 요청에 예외 대신 null을 주입한다. */
    boolean required() default true;
}
