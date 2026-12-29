package com.donggree.global.config;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralErrorCode;
import com.donggree.global.auth.AdminAccess;
import com.donggree.global.auth.JwtAuthFilter;
import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.global.auth.MemberAccessGuard;
import com.donggree.global.logging.RequestDiagnostics;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.util.MimeTypeUtils;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Spring Security 설정.
 * OAuth2 로그인(카카오)과 JWT 인증 필터를 조합한다.
 * OAuth2 로그인 시 임시 세션을 사용하고, 이후 API 요청은 JWT로 인증한다.
 * CORS는 app.cors.allowed-origins 프로퍼티에서 허용 Origin을 읽어 설정한다.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Value("${app.cors.allowed-origins}")
    private String allowedOrigins;

    private static final String[] PERMIT_URIS = {
        "/auth/refresh",
        "/oauth2/authorization/**",
        "/swagger-ui.html",
        "/swagger-ui/**",
        "/swagger-resources/**",
        "/v3/api-docs/**",
        "/docs/**",
        "/actuator/health",
        // Prometheus 가 메트릭을 수집(scrape)하는 엔드포인트. 인증 없이 접근 가능해야 한다.
        // 운영에서는 리버스 프록시(Caddy)에서 외부의 /actuator/* 접근을 차단하고,
        // 내부망의 Prometheus 컨테이너만 도달하도록 둔다. (또는 management.server.port 분리)
        "/actuator/prometheus"
    };

    // 승인된 교직원이 조회할 수 있는 관리자 API. 과목 관리·졸업 요건 관리 화면의 목록·선택지 조회만 연다(저장은 전체 관리자만).
    private static final String[] STAFF_READABLE_ADMIN_URIS = {
        "/api/admin/course-classifications",
        "/api/admin/area-types",
        "/api/admin/colleges",
        "/api/admin/departments",
        "/api/admin/rule-types",
        "/api/admin/graduation-rules",
        "/api/admin/requirement-sets",
        "/api/admin/requirement-sets/*"
    };

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtTokenProvider jwtTokenProvider,
            OAuth2UserService<OAuth2UserRequest, OAuth2User> oAuth2UserService,
            AuthenticationSuccessHandler oAuthSuccessHandler,
            AuthenticationFailureHandler oAuthFailureHandler,
            ObjectMapper objectMapper,
            Environment env,
            ObjectProvider<MemberAccessGuard> accessGuard,
            ObjectProvider<org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver> resolver,
            ObjectProvider<
                            org.springframework.security.oauth2.client.web.AuthorizationRequestRepository<
                                    org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest>>
                    requests,
            AdminAccess adminAccess)
            throws Exception {
        // 정지 회원은 기존 로그인 토큰으로도 요청하지 못하게 필터에서 바로 막는다.
        JwtAuthFilter jwtAuthFilter = new JwtAuthFilter(jwtTokenProvider, accessGuard.getIfAvailable(), objectMapper);
        boolean isLocal = Arrays.asList(env.getActiveProfiles()).contains("local");
        CorsConfiguration corsConfiguration = corsConfiguration();
        UrlBasedCorsConfigurationSource corsSource = new UrlBasedCorsConfigurationSource();
        corsSource.registerCorsConfiguration("/**", corsConfiguration);
        http.cors(cors -> cors.configurationSource(corsSource))
                // 쿠키를 사용하는 갱신과 가입 대기 및 연동 절차는 허용한 브라우저 출처에서만 처리한다.
                // 기존 브라우저는 CORS 허용 출처가 확인될 때에만 별도 CSRF 토큰 없이 갱신한다.
                .csrf(csrf -> csrf.requireCsrfProtectionMatcher(
                                new org.springframework.security.web.util.matcher.OrRequestMatcher(
                                        PathPatternRequestMatcher.withDefaults()
                                                .matcher(HttpMethod.POST, "/auth/refresh"),
                                        PathPatternRequestMatcher.withDefaults()
                                                .matcher(HttpMethod.POST, "/auth/social/**")))
                        .ignoringRequestMatchers(request -> hasTrustedSourceOrigin(request, corsConfiguration)))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                // API 인증은 JWT(Bearer)로만 한다. OAuth 로그인 성공 인증을 세션에 저장/복원하지 않아
                // 이후 요청이 외부 제공자의 세션으로 인증되는 것을 막는다. (OAuth 핸드셰이크용 세션은 별개로 유지)
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers(PERMIT_URIS).permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/auth/social/status").permitAll();
                    auth.requestMatchers(
                                    HttpMethod.POST,
                                    "/auth/social/signup",
                                    "/auth/social/link",
                                    "/auth/social/confirm",
                                    "/auth/social/cancel")
                            .permitAll();
                    if (isLocal) {
                        auth.requestMatchers("/auth/test-login").permitAll();
                    }
                    // 정각원의 비밀 비회원 플레이. 진행은 토큰으로만 오가고 DB·통계·포인트를 쓰지 않는다.
                    auth.requestMatchers(
                                    HttpMethod.POST,
                                    "/api/games/mystery/guest/today",
                                    "/api/games/mystery/guest/guesses")
                            .permitAll();
                    // FAQ는 비로그인 홈의 푸터에서도 들어올 수 있어야 하므로 읽기만 공개한다.
                    auth.requestMatchers(HttpMethod.GET, "/api/faqs").permitAll();
                    // 이미지는 <img>로 불러오므로 읽기만 공개한다(추측할 수 없는 저장 키, 업로드는 로그인 필요).
                    // /api/clubs/images/*는 폴더 도입 전 디스크 저장 주소 호환용이다.
                    auth.requestMatchers(HttpMethod.GET, "/api/images/**", "/api/clubs/images/*")
                            .permitAll();
                    // 동아리 목록·배너·상세(동아리별 검색 주소)와 동아리 사이트맵은 비로그인에게도 공개한다.
                    // 상세 패턴(/api/clubs/*)이 내 찜 목록까지 열지 않도록 찜 목록을 먼저 인증 대상으로 둔다. 찜·요청·쓰기는 로그인 필요.
                    auth.requestMatchers(HttpMethod.GET, "/api/clubs/favorites").authenticated();
                    auth.requestMatchers(HttpMethod.GET, "/api/clubs", "/api/clubs/*", "/api/sitemap/clubs.xml")
                            .permitAll();
                    // 동글맵 열람(목록·상세·리뷰 목록)과 장소 사이트맵은 비로그인에게도 공개한다.
                    // 상세 패턴(/api/places/*)이 중복 확인·내 북마크 목록까지 열지 않도록 둘을 먼저 인증 대상으로 둔다. 쓰기는 모두 인증 필요.
                    auth.requestMatchers(HttpMethod.GET, "/api/places/duplicates", "/api/places/bookmarks")
                            .authenticated();
                    auth.requestMatchers(
                                    HttpMethod.GET,
                                    "/api/places",
                                    "/api/places/*",
                                    "/api/places/*/reviews",
                                    "/api/sitemap/places.xml")
                            .permitAll();
                    // 울타리치기 판 발급·힌트는 비회원도 플레이할 수 있게 공개한다. 완성 기록·통계는 인증이 필요하다.
                    auth.requestMatchers(HttpMethod.POST, "/api/games/fence/puzzles", "/api/games/fence/hints")
                            .permitAll();
                    // 승인된 교직원은 관리자 화면 중 과목·졸업 요건 조회, FAQ 작성·수정, PDF 리포트 테스트만 쓴다.
                    // FAQ 삭제·신고·회원·장소·동아리 관리와 과목·졸업 요건 저장은 아래 규칙대로 전체 관리자만 쓴다.
                    // 승인 여부는 DB로 확인하며, 컨트롤러의 @PreAuthorize("@adminAccess.allowsStaff(authentication)")로 2차 방어한다.
                    AuthorizationManager<RequestAuthorizationContext> adminOrApprovedStaff =
                            (authentication, context) ->
                                    new AuthorizationDecision(adminAccess.allowsStaff(authentication.get()));
                    auth.requestMatchers(HttpMethod.GET, STAFF_READABLE_ADMIN_URIS)
                            .access(adminOrApprovedStaff);
                    auth.requestMatchers(HttpMethod.POST, "/api/admin/faqs", "/api/admin/reports/preview")
                            .access(adminOrApprovedStaff);
                    auth.requestMatchers(HttpMethod.PUT, "/api/admin/faqs/*").access(adminOrApprovedStaff);
                    // 관리자 영역은 경로 단위로 1차 방어한다. (SUPER_ADMIN 전용 엔드포인트는 컨트롤러의 @PreAuthorize로 2차 방어)
                    // RoleHierarchy에 의해 SUPER_ADMIN은 ADMIN 권한을 포함한다.
                    auth.requestMatchers("/api/admin/**").hasRole("ADMIN");
                    auth.anyRequest().authenticated();
                })
                // 인증/인가 실패도 일반 API와 동일한 ApiResponse 봉투(JSON)로 응답한다.
                // (이전에는 sendError로 Spring 기본 에러 JSON이 나가 프론트가 code로 분기할 수 없었다.)
                .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, authException) -> {
                            RequestDiagnostics.failure(
                                    request, "AUTH401_1", "authentication", "인증 정보 부재 또는 유효하지 않은 토큰", authException);
                            writeErrorResponse(response, GeneralErrorCode.UNAUTHORIZED, objectMapper);
                        })
                        .accessDeniedHandler((request, response, accessDeniedException) -> {
                            RequestDiagnostics.failure(
                                    request, "AUTH403_1", "authorization", "요청 권한 부족", accessDeniedException);
                            writeErrorResponse(response, GeneralErrorCode.FORBIDDEN, objectMapper);
                        }))
                .oauth2Login(oauth -> oauth.authorizedClientRepository(new LoginOnlyClients())
                        .authorizationEndpoint(endpoint -> {
                            requests.ifAvailable(endpoint::authorizationRequestRepository);
                            resolver.ifAvailable(endpoint::authorizationRequestResolver);
                        })
                        .tokenEndpoint(endpoint -> endpoint.accessTokenResponseClient(SocialClients.tokenClient()))
                        .redirectionEndpoint(endpoint -> endpoint.baseUri("/oauth/callback/*"))
                        .userInfoEndpoint(userInfo -> userInfo.userService(oAuth2UserService))
                        .successHandler(oAuthSuccessHandler)
                        .failureHandler(oAuthFailureHandler))
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    /**
     * 역할 계층을 정의한다. 상위 역할은 하위 역할의 권한을 모두 포함한다.
     * SUPER_ADMIN > ADMIN > STUDENT. 회원 역할에 ADMIN은 더 이상 없지만(V14_2에서 SUPER_ADMIN으로 변경)
     * 기존 {@code hasRole('ADMIN')} 검사가 그대로 동작하도록 계층에 남긴다. STAFF·EXTERNAL은 관리자 권한이 없다.
     * 이 빈은 메서드 시큐리티(@PreAuthorize)와 HTTP 경로 인가 모두에 자동 적용된다.
     */
    /** 관리자 화면 중 승인된 교직원에게 연 기능의 접근 판정. @PreAuthorize에서 {@code @adminAccess}로 부른다. */
    @Bean
    public AdminAccess adminAccess(RoleHierarchy roleHierarchy, ObjectProvider<MemberAccessGuard> accessGuard) {
        return new AdminAccess(roleHierarchy, accessGuard);
    }

    @Bean
    public RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.withDefaultRolePrefix()
                .role("SUPER_ADMIN")
                .implies("ADMIN")
                .role("ADMIN")
                .implies("STUDENT")
                .build();
    }

    /**
     * 인증/인가 실패 시 ApiResponse 봉투를 JSON으로 직접 응답에 기록한다.
     * 일반 API의 GeneralExceptionAdvice 응답과 동일한 형식을 유지하기 위함이다.
     */
    private void writeErrorResponse(HttpServletResponse response, GeneralErrorCode code, ObjectMapper objectMapper)
            throws IOException {
        response.setStatus(code.getStatus().value());
        response.setContentType(MimeTypeUtils.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ApiResponse.onFailure(code));
    }

    private static boolean hasTrustedSourceOrigin(HttpServletRequest request, CorsConfiguration config) {
        String origin = request.getHeader(HttpHeaders.ORIGIN);
        if (origin != null) {
            return !"null".equals(origin) && config.checkOrigin(origin) != null;
        }

        String referer = request.getHeader(HttpHeaders.REFERER);
        if (referer == null) return false;

        try {
            URI source = URI.create(referer);
            if (source.getHost() == null || source.getUserInfo() != null) return false;
            return config.checkOrigin(source.getScheme() + "://" + source.getRawAuthority()) != null;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private CorsConfiguration corsConfiguration() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(allowedOrigins.split(",")));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("X-Request-ID"));
        config.setAllowCredentials(true);

        return config;
    }
}
