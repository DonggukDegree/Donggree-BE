package com.donggree.global.auth;

import org.springframework.core.MethodParameter;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/**
 * {@link LoginMemberId} 어노테이션이 붙은 파라미터에 로그인 회원 ID를 주입하는 리졸버.
 * JwtAuthFilter가 SecurityContext에 설정한 Authentication의 principal(Long memberId)을 꺼낸다.
 * {@code required = false}이면 비로그인 요청에 null을 주입한다.
 */
@Component
public class LoginMemberIdArgumentResolver implements HandlerMethodArgumentResolver {

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(LoginMemberId.class)
                && parameter.getParameterType().equals(Long.class);
    }

    @Override
    public Object resolveArgument(
            MethodParameter parameter,
            ModelAndViewContainer mavContainer,
            NativeWebRequest webRequest,
            WebDataBinderFactory binderFactory) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (isAnonymous(authentication)) {
            LoginMemberId annotation = parameter.getParameterAnnotation(LoginMemberId.class);
            if (annotation != null && !annotation.required()) {
                return null;
            }
            throw new IllegalStateException("인증 정보가 존재하지 않습니다.");
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof Long memberId) {
            return memberId;
        }

        throw new IllegalStateException(
                "인증 principal 타입이 올바르지 않습니다: " + principal.getClass().getName());
    }

    /** 인증 객체가 없거나 Spring Security 익명 인증(permitAll 경로의 비로그인 요청)이면 비로그인으로 본다. */
    private static boolean isAnonymous(Authentication authentication) {
        return authentication == null
                || authentication.getPrincipal() == null
                || authentication instanceof AnonymousAuthenticationToken;
    }
}
