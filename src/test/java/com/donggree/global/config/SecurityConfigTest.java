package com.donggree.global.config;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.donggree.curriculum.CurriculumLookupService;
import com.donggree.global.auth.JwtProperties;
import com.donggree.global.auth.JwtTokenProvider;
import com.donggree.transcript.internal.application.ReportDepartmentService;
import com.donggree.transcript.internal.application.TranscriptCommandService;
import com.donggree.transcript.internal.application.query.TranscriptQueryService;
import com.donggree.user.UserIdentityService;
import com.donggree.user.internal.application.AuthService;
import com.donggree.user.internal.application.UserCommandService;
import com.donggree.user.internal.application.UserQueryService;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.autoconfigure.aop.AopAutoConfiguration;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.client.userinfo.DefaultOAuth2UserService;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@WebMvcTest(properties = {"app.features.roadmap=true", "app.features.notification=true"})
// 운영처럼 클래스 프록시를 쓰게 한다. 없으면 Swagger 인터페이스를 구현한 @PreAuthorize 컨트롤러가
// 인터페이스 프록시가 되어 핸들러 매핑에서 빠진다.
@ImportAutoConfiguration(AopAutoConfiguration.class)
@Import({
    com.donggree.transcript.internal.presentation.TranscriptReportAssembler.class,
    SecurityConfig.class,
    ServletFilterConfig.class,
    SecurityConfigTest.TestConfig.class
})
class SecurityConfigTest {
    @Autowired
    private MeterRegistry meterRegistry;

    @Test
    void 요약_API_실제_보안_필터에서도_학생과_관리자_운영_지표를_구분한다() throws Exception {
        meterRegistry.clear();
        given(graduationQueryService.getReport(999L))
                .willReturn(new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel(
                        new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.Summary(
                                0, 0, 130, 130, java.math.BigDecimal.ZERO, false, java.util.List.of()),
                        java.util.List.of(),
                        false,
                        null));
        // 배포 전 발급된 ADMIN 토큰은 SUPER_ADMIN과 같이 관리자 지표로 센다.
        for (String role : new String[] {"STUDENT", "ADMIN", "SUPER_ADMIN"}) {
            mockMvc.perform(get("/api/reports/summary")
                            .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(999L, role)))
                    .andExpect(status().isOk());
        }
        org.assertj.core.api.Assertions.assertThat(meterRegistry
                        .get("donggree.operation")
                        .tags("operation", "report_summary", "actor", "student", "code", "COMMON200_1")
                        .timer()
                        .count())
                .isEqualTo(1);
        org.assertj.core.api.Assertions.assertThat(meterRegistry
                        .get("donggree.operation")
                        .tags("operation", "report_summary", "actor", "admin")
                        .timer()
                        .count())
                .isEqualTo(2);
        mockMvc.perform(get("/api/reports/summary")).andExpect(status().isUnauthorized());
        org.assertj.core.api.Assertions.assertThat(meterRegistry
                        .get("donggree.operation")
                        .tags("http_status", "401", "outcome", "failure", "actor", "unknown")
                        .timer()
                        .count())
                .isEqualTo(1);
    }

    @Test
    void 추리게임은_로그인이_필요하고_학교인증_서비스는_호출하지_않는다() throws Exception {
        mockMvc.perform(get("/api/games/mystery/today")).andExpect(status().isUnauthorized());
        var options = java.util.List.of(
                new com.donggree.mystery.internal.application.readmodel.MysteryTodayReadModel.Option("D1", "학과"));
        given(mysteryQueryService.today(999L))
                .willReturn(new com.donggree.mystery.internal.application.readmodel.MysteryTodayReadModel(
                        java.time.LocalDate.of(2026, 11, 19),
                        java.time.Instant.parse("2026-11-19T15:00:00Z"),
                        "NOT_STARTED",
                        options,
                        options,
                        options,
                        java.util.List.of(),
                        new com.donggree.mystery.internal.application.readmodel.MysteryTodayReadModel.Statistics(
                                0, 0, 0, null, 0, "BRONZE"),
                        null));
        mockMvc.perform(get("/api/games/mystery/today")
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(999L, "STUDENT")))
                .andExpect(status().isOk());
    }

    @Test
    void 울타리치기_판_발급과_힌트는_비회원도_쓰고_완성과_통계는_로그인이_필요하다() throws Exception {
        given(fencePuzzleService.issue(5))
                .willReturn(new com.donggree.fence.internal.application.readmodel.FencePuzzleReadModel(
                        5, java.util.List.of(), "token", 3));
        mockMvc.perform(post("/api/games/fence/puzzles")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"size\":5}"))
                .andExpect(status().isOk());
        given(fencePuzzleService.hint(org.mockito.ArgumentMatchers.any()))
                .willReturn(new com.donggree.fence.internal.application.readmodel.FenceHintReadModel(0, "FENCE", 1, 2));
        mockMvc.perform(post("/api/games/fence/hints")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"t\",\"state\":\"0\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/games/fence/completions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"t\",\"state\":\"0\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/games/fence/statistics")).andExpect(status().isUnauthorized());
        // 판 발급만 연 것이 같은 경로의 다른 메서드까지 열지 않았는지 확인한다.
        mockMvc.perform(get("/api/games/fence/puzzles")).andExpect(status().isUnauthorized());
    }

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private com.donggree.notification.internal.application.NotificationService notificationService;

    @MockitoBean
    private com.donggree.notification.internal.application.PushSubscriptionService pushSubscriptionService;

    @MockitoBean
    private com.donggree.notification.internal.application.AdminNotificationService adminNotificationService;

    @Test
    void 알림은_로그인_회원만_보고_발송은_전체_관리자만_한다() throws Exception {
        mockMvc.perform(get("/api/notifications")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/notifications")
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(1L, "EXTERNAL")))
                .andExpect(status().isOk());

        String body = "{\"topic\":\"NOTICE\",\"title\":\"점검 안내\",\"link\":\"/faq\"}";
        for (String role : new String[] {"STUDENT", "STAFF", "EXTERNAL"}) {
            mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                    "/api/admin/notifications")
                            .contentType("application/json")
                            .content(body)
                            .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(1L, role)))
                    .andExpect(status().isForbidden());
        }
        org.mockito.Mockito.verifyNoInteractions(adminNotificationService);
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                                "/api/admin/notifications")
                        .contentType("application/json")
                        .content(body)
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(1L, "SUPER_ADMIN")))
                .andExpect(status().isOk());
    }

    @MockitoBean
    private com.donggree.fence.internal.application.FencePuzzleService fencePuzzleService;

    @MockitoBean
    private com.donggree.fence.internal.application.FenceCommandService fenceCommandService;

    @MockitoBean
    private com.donggree.fence.internal.application.FenceQueryService fenceQueryService;

    @Autowired
    private JwtTokenProvider jwtTokenProvider;

    @MockitoBean
    private com.donggree.mystery.internal.application.MysteryQueryService mysteryQueryService;

    @MockitoBean
    private com.donggree.mystery.internal.application.MysteryCommandService mysteryCommandService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubQueryService clubQueryService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubCommandService clubCommandService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubRequestQueryService clubRequestQueryService;

    @MockitoBean
    private com.donggree.club.internal.application.admin.AdminClubQueryService adminClubQueryService;

    @MockitoBean
    private com.donggree.club.internal.application.admin.AdminClubCommandService adminClubCommandService;

    @MockitoBean
    private com.donggree.club.internal.application.admin.AdminClubVisibilityService adminClubVisibilityService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubBannerQueryService clubBannerQueryService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubFavoriteService clubFavoriteService;

    @MockitoBean
    private com.donggree.club.internal.application.ClubImageService clubImageService;

    @MockitoBean
    private com.donggree.global.storage.ImageStorage imageStorage;

    @MockitoBean
    private com.donggree.club.internal.application.admin.AdminClubBannerCommandService adminClubBannerCommandService;

    @MockitoBean
    private com.donggree.mystery.internal.application.MysteryGuestService mysteryGuestService;

    @MockitoBean
    private AuthService authService;

    @Test
    void 허용_출처의_기존_FE_갱신_요청은_별도_CSRF_토큰_없이_처리한다() throws Exception {
        given(authService.refreshAccessToken("valid-refresh")).willReturn("new-access");
        mockMvc.perform(post("/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "http://localhost:3000")
                        .cookie(new Cookie("refreshToken", "valid-refresh"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, org.hamcrest.Matchers.containsString("no-store")))
                .andExpect(jsonPath("$.result.accessToken").value("new-access"));
    }

    @Test
    void Origin이_없어도_허용_출처의_Referer가_있으면_갱신한다() throws Exception {
        given(authService.refreshAccessToken("valid-refresh")).willReturn("new-access");
        mockMvc.perform(post("/auth/refresh")
                        .header(HttpHeaders.REFERER, "http://localhost:3000/clubs")
                        .cookie(new Cookie("refreshToken", "valid-refresh")))
                .andExpect(status().isOk());
    }

    @Test
    void 출처를_확인할_수_없는_쿠키_갱신_요청은_서비스에_도달하지_않는다() throws Exception {
        mockMvc.perform(post("/auth/refresh").cookie(new Cookie("refreshToken", "valid-refresh")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/auth/refresh")
                        .header(HttpHeaders.ORIGIN, "https://untrusted.example")
                        .header(HttpHeaders.REFERER, "http://localhost:3000/clubs")
                        .cookie(new Cookie("refreshToken", "valid-refresh")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/auth/refresh")
                        .header(HttpHeaders.REFERER, "http://localhost:3001/clubs")
                        .cookie(new Cookie("refreshToken", "valid-refresh")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(authService);
    }

    @MockitoBean
    private UserQueryService userQueryService;

    @MockitoBean
    private UserCommandService userCommandService;

    @MockitoBean
    private com.donggree.transcript.internal.application.TranscriptUploadTelemetry transcriptUploadTelemetry;

    @MockitoBean
    private com.donggree.user.internal.application.SchoolEmailVerificationCommandService schoolEmailVerifications;

    @Test
    void 수강_로드맵은_로그인이_필요하다() throws Exception {
        mockMvc.perform(get("/api/roadmap")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/roadmap/recommendations")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/roadmap")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"semesters\":[],\"courses\":[],\"checkedKeys\":[]}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(roadmapQueryService, roadmapCommandService, roadmapRecommendationQueryService);
    }

    @Test
    void 학교이메일_인증_API는_로그인이_필요하다() throws Exception {
        String endpoint = "/api/users/me/school-email-verification";
        mockMvc.perform(get(endpoint)).andExpect(status().isUnauthorized());
        mockMvc.perform(post(endpoint + "/codes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"localPart\":\"student\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post(endpoint + "/confirm")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"localPart\":\"student\",\"code\":\"012345\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(schoolEmailVerifications);
    }

    @Test
    void 학교이메일_코드요청은_토큰의_회원에게_연결한다() throws Exception {
        var command = new com.donggree.user.internal.application.command.RequestSchoolEmailCodeCommand("student");
        given(schoolEmailVerifications.requestCode(999L, command))
                .willReturn(new com.donggree.user.internal.application.command.SchoolEmailCodeRequestResult(
                        "student@dgu.ac.kr", 300, 60));
        mockMvc.perform(post("/api/users/me/school-email-verification/codes")
                        .header("Authorization", "Bearer " + jwtTokenProvider.generateAccessToken(999L, "STUDENT"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"localPart\":\"student\",\"memberId\":1}"))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(schoolEmailVerifications).requestCode(999L, command);
    }

    @MockitoBean
    private TranscriptQueryService transcriptQueryService;

    @MockitoBean
    private TranscriptCommandService transcriptCommandService;

    @MockitoBean
    private ReportDepartmentService reportDepartmentService;

    @MockitoBean
    private CurriculumLookupService curriculumLookupService;

    @MockitoBean
    private UserIdentityService memberIdentityService;

    @MockitoBean
    private com.donggree.user.UserLookupService userLookupService;

    @MockitoBean
    private com.donggree.transcript.TranscriptPreviewService transcriptPreviewService;

    @MockitoBean
    private com.donggree.graduation.internal.application.query.GraduationQueryService graduationQueryService;

    @MockitoBean
    private com.donggree.roadmap.internal.application.RoadmapQueryService roadmapQueryService;

    @MockitoBean
    private com.donggree.roadmap.internal.application.RoadmapCommandService roadmapCommandService;

    @MockitoBean
    private com.donggree.roadmap.internal.application.RoadmapRecommendationQueryService
            roadmapRecommendationQueryService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.courseclassification.CourseClassificationQueryService
            courseClassificationQueryService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.courseclassification.CourseClassificationCommandService
            courseClassificationCommandService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.graduationrule.GraduationRuleQueryService
            graduationRuleQueryService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.graduationrule.GraduationRuleCommandService
            graduationRuleCommandService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.requirementset.RequirementSetQueryService
            requirementSetQueryService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.requirementset.RequirementSetCommandService
            requirementSetCommandService;

    @MockitoBean
    private com.donggree.curriculum.internal.application.DepartmentQueryService departmentQueryService;

    @MockitoBean
    private com.donggree.point.internal.application.PointQueryService pointQueryService;

    @MockitoBean
    private com.donggree.point.internal.application.PointRewardService pointRewardService;

    @MockitoBean
    private com.donggree.support.internal.application.FaqQueryService faqQueryService;

    @MockitoBean
    private com.donggree.support.internal.application.FaqCommandService faqCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceQueryService placeQueryService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceCommandService placeCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceBookmarkService placeBookmarkService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceReportCommandService placeReportCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.AdminPlaceCommandService adminPlaceCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceReviewQueryService placeReviewQueryService;

    @MockitoBean
    private com.donggree.place.internal.application.PlaceReviewCommandService placeReviewCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.ReviewReportCommandService reviewReportCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.AdminReviewCommandService adminReviewCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.admin.AdminReportQueryService adminReportQueryService;

    @MockitoBean
    private com.donggree.place.internal.application.admin.AdminReportCommandService adminReportCommandService;

    @MockitoBean
    private com.donggree.place.internal.application.admin.AdminMemberService adminMemberService;

    @MockitoBean
    private com.donggree.place.internal.application.admin.AdminContentQueryService adminContentQueryService;

    @MockitoBean
    private com.donggree.global.auth.MemberAccessGuard memberAccessGuard;

    @TestConfiguration
    static class TestConfig {
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }

        @Bean
        JwtTokenProvider jwtTokenProvider() {
            return new JwtTokenProvider(new JwtProperties(
                    "test-secret-key-for-unit-testing-only-must-be-at-least-256-bits-long", 1_800_000L, 604_800_000L));
        }

        @Bean
        OAuth2UserService<OAuth2UserRequest, OAuth2User> oAuth2UserService() {
            return new DefaultOAuth2UserService();
        }

        @Bean
        AuthenticationSuccessHandler oAuthSuccessHandler() {
            return (request, response, authentication) -> {};
        }

        @Bean
        AuthenticationFailureHandler oAuthFailureHandler() {
            return (request, response, exception) -> {};
        }

        @RestController
        static class TestController {

            @GetMapping("/auth/refresh")
            String authRefresh() {
                return "ok";
            }

            @GetMapping("/auth/logout")
            String authLogout() {
                return "ok";
            }

            @GetMapping("/api/protected")
            String protectedEndpoint() {
                return "protected";
            }

            @GetMapping("/api/admin/ping")
            String adminPing() {
                return "admin";
            }
        }
    }

    @Test
    void 실제_보안실패_로그는_요청ID와_원인코드를_포함한다() throws Exception {
        var logger = (ch.qos.logback.classic.Logger)
                org.slf4j.LoggerFactory.getLogger(com.donggree.global.logging.RequestDiagnostics.class);
        var appender = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>() {
            @Override
            protected void append(ch.qos.logback.classic.spi.ILoggingEvent event) {
                event.prepareForDeferredProcessing();
                super.append(event);
            }
        };
        appender.start();
        logger.addAppender(appender);
        try {
            var result = mockMvc.perform(get("/api/protected").header("Authorization", "Bearer TOKEN_SECRET"))
                    .andExpect(status().isUnauthorized())
                    .andReturn();
            org.assertj.core.api.Assertions.assertThat(appender.list).hasSize(1);
            var event = appender.list.getFirst();
            org.assertj.core.api.Assertions.assertThat(event.getMDCPropertyMap())
                    .containsEntry("request_id", result.getResponse().getHeader("X-Request-ID"));
            var fields = event.getKeyValuePairs().stream()
                    .collect(java.util.stream.Collectors.toMap(k -> k.key, k -> k.value));
            org.assertj.core.api.Assertions.assertThat(fields)
                    .containsEntry("code", "AUTH401_1")
                    .containsEntry("auth_reason", "TOKEN_INVALID");
            appender.list.clear();
            mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("STUDENT")))
                    .andExpect(status().isForbidden());
            org.assertj.core.api.Assertions.assertThat(appender.list).hasSize(1);
            var denied = appender.list.getFirst().getKeyValuePairs().stream()
                    .collect(java.util.stream.Collectors.toMap(k -> k.key, k -> k.value));
            org.assertj.core.api.Assertions.assertThat(denied)
                    .containsEntry("code", "AUTH403_1")
                    .containsEntry("stage", "authorization");
        } finally {
            logger.detachAppender(appender);
            appender.stop();
        }
    }

    private String bearer(String role) {
        return "Bearer " + jwtTokenProvider.generateAccessToken(1L, role);
    }

    @Test
    void PDF_미리보기는_비로그인_접근_차단() throws Exception {
        mockMvc.perform(multipart("/api/admin/reports/preview").file("file", new byte[] {1}))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(transcriptPreviewService, graduationQueryService);
    }

    @Test
    void PDF_미리보기는_학생_접근_차단() throws Exception {
        mockMvc.perform(multipart("/api/admin/reports/preview")
                        .file("file", new byte[] {1})
                        .header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transcriptPreviewService, graduationQueryService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ADMIN", "SUPER_ADMIN"})
    void PDF_미리보기는_관리자_역할만으로_허용하고_본인확인과_저장_미호출(String role) throws Exception {
        var report = new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel(
                new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel.Summary(
                        0, 0, 130, 130, java.math.BigDecimal.ZERO, false, java.util.List.of()),
                java.util.List.of(),
                false,
                null);
        given(graduationQueryService.preview(any()))
                .willReturn(new com.donggree.graduation.internal.application.readmodel.ReportPreviewReadModel(
                        report, java.util.Map.of()));
        mockMvc.perform(multipart("/api/admin/reports/preview")
                        .file("file", new byte[] {1})
                        .header("Authorization", bearer(role)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.report.summary.targetCredits").value(130));
        verifyNoInteractions(memberIdentityService, transcriptCommandService, userCommandService);
    }

    @Test
    void 관리자_장소_상세와_회원_포인트는_학생_접근을_막고_관리자만_허용한다() throws Exception {
        given(pointQueryService.getAdminMemberPoints(7L))
                .willReturn(new com.donggree.point.internal.application.readmodel.AdminMemberPointsReadModel(
                        100, java.util.List.of()));

        mockMvc.perform(get("/api/admin/places/10").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/members/7/points").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(adminReportQueryService, pointQueryService);

        mockMvc.perform(get("/api/admin/places/10").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/admin/members/7/points").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.totalPoints").value(100));
    }

    // role 클레임이 없는 토큰(구버전 액세스 토큰)을 모사한다. 리프레시 토큰은 memberId만 담고 role이 없다.
    private String bearerWithoutRole() {
        return "Bearer " + jwtTokenProvider.generateRefreshToken(1L);
    }

    @Test
    void auth_refresh는_인증_없이_접근할_수_있다() throws Exception {
        mockMvc.perform(get("/auth/refresh")).andExpect(status().isOk());
    }

    @Test
    void auth_logout은_인증이_필요하다() throws Exception {
        mockMvc.perform(get("/auth/logout")).andExpect(status().isUnauthorized());
    }

    @Test
    void 인증되지_않은_요청은_401을_ApiResponse_봉투로_반환한다() throws Exception {
        mockMvc.perform(get("/api/protected"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.isSuccess").value(false))
                .andExpect(jsonPath("$.code").value("AUTH401_1"));
    }

    @Test
    void 관리자_경로는_인증_없이_접근하면_401을_반환한다() throws Exception {
        mockMvc.perform(get("/api/admin/ping")).andExpect(status().isUnauthorized());
    }

    // FAQ는 비로그인 홈의 푸터에서도 들어올 수 있어야 해서 읽기만 열어 뒀다.
    @Test
    void FAQ_조회는_인증_없이_접근할_수_있다() throws Exception {
        mockMvc.perform(get("/api/faqs")).andExpect(status().isOk());
    }

    // 동글맵 열람(목록·상세·리뷰 목록)과 사이트맵은 비로그인에게 공개하고, 중복 확인과 쓰기는 로그인이 필요하다.
    // 쓰기의 학생 인증 여부는 응용 서비스가 검증한다.
    @Test
    void 동글맵_목록과_상세는_비로그인도_조회하고_중복확인과_쓰기는_로그인이_필요하다() throws Exception {
        given(placeQueryService.getPlace(1L))
                .willThrow(new com.donggree.global.apiPayload.exception.GeneralException(
                        com.donggree.place.internal.application.exception.PlaceErrorCode.PLACE_NOT_FOUND));
        mockMvc.perform(get("/api/places")).andExpect(status().isOk());
        // 보안을 통과해 서비스까지 가고, 숨김·없는 장소는 회원과 같게 404다.
        mockMvc.perform(get("/api/places/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLACE404_1"));
        mockMvc.perform(get("/api/places/duplicates")
                        .param("name", "동국반점")
                        .param("latitude", "37.5585")
                        .param("longitude", "126.999"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/places")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/places/1/info")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        // 상세 패턴(/api/places/*)이 내 북마크 목록을 열지 않고, 북마크 저장·해제도 로그인이 필요하다.
        mockMvc.perform(get("/api/places/bookmarks")).andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/places/1/bookmark"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                        "/api/places/1/bookmark"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(placeBookmarkService);
        org.mockito.Mockito.verify(placeQueryService, org.mockito.Mockito.never())
                .findDuplicates(
                        any(), org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.anyDouble());
        verifyNoInteractions(placeCommandService);

        mockMvc.perform(get("/api/places").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/places/bookmarks").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
    }

    // 다른 공개 경로처럼 잘못되거나 만료된 토큰은 비로그인으로 처리한다.
    @Test
    void 동글맵_공개_조회는_잘못된_토큰이면_비로그인으로_처리한다() throws Exception {
        given(placeReviewQueryService.getReviews(
                        org.mockito.ArgumentMatchers.isNull(),
                        org.mockito.ArgumentMatchers.eq(1L),
                        org.mockito.ArgumentMatchers.isNull()))
                .willReturn(new com.donggree.place.internal.application.readmodel.PlaceReviewPageReadModel(
                        java.util.List.of(), null, null));
        mockMvc.perform(get("/api/places").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/places/1/reviews").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.myReview").isEmpty());
        mockMvc.perform(get("/api/places/duplicates")
                        .header("Authorization", "Bearer invalid.token.value")
                        .param("name", "동국반점")
                        .param("latitude", "37.5585")
                        .param("longitude", "126.999"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 장소_사이트맵은_비로그인도_XML로_받는다() throws Exception {
        given(placeQueryService.getSitemapEntries())
                .willReturn(java.util.List.of(
                        new com.donggree.place.internal.application.readmodel.PlaceSitemapEntryReadModel(
                                3L, java.time.LocalDateTime.of(2026, 11, 30, 23, 10))));
        mockMvc.perform(get("/api/sitemap/places.xml"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .contentTypeCompatibleWith(MediaType.APPLICATION_XML))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(org.hamcrest.Matchers.containsString(
                                "<loc>https://donggree.site/map/places/3</loc><lastmod>2026-11-30</lastmod>")));
        mockMvc.perform(post("/api/sitemap/places.xml")).andExpect(status().isUnauthorized());
    }

    @Test
    void 동아리_목록_배너_상세_사이트맵은_비로그인도_조회하고_찜_요청_쓰기는_로그인이_필요하다() throws Exception {
        given(clubQueryService.getClubs(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any()))
                .willReturn(new com.donggree.club.internal.application.readmodel.ClubPageReadModel(
                        java.util.List.of(), null, 0));
        mockMvc.perform(get("/api/clubs")).andExpect(status().isOk());
        mockMvc.perform(get("/api/clubs").header("Authorization", "Bearer invalid.token.value"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/clubs/banners")).andExpect(status().isOk());
        // 비로그인도 상세까지 도달한다(없는 동아리라 404, 인증 거부 401이 아님).
        given(clubQueryService.getClub(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(1L)))
                .willThrow(new com.donggree.global.apiPayload.exception.GeneralException(
                        com.donggree.club.internal.application.exception.ClubErrorCode.CLUB_NOT_FOUND));
        mockMvc.perform(get("/api/clubs/1")).andExpect(status().isNotFound());
        // 비로그인 상세는 회원 ID 없이 조회해 운영진 정보를 가린다.
        org.mockito.Mockito.verify(clubQueryService)
                .getClub(org.mockito.ArgumentMatchers.isNull(), org.mockito.ArgumentMatchers.eq(1L));
        given(clubQueryService.getSitemapEntries()).willReturn(java.util.List.of());
        mockMvc.perform(get("/api/sitemap/clubs.xml")).andExpect(status().isOk());
        mockMvc.perform(post("/api/sitemap/clubs.xml")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/clubs/favorites")).andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                        "/api/clubs/1/favorite"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/clubs/me/requests")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/clubs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/clubs").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
        verifyNoInteractions(clubCommandService);
        given(clubImageService.load("3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp"))
                .willReturn(new com.donggree.club.internal.application.readmodel.ClubImageFile(
                        "image/webp", new byte[] {1}));
        mockMvc.perform(get("/api/clubs/images/3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp"))
                .andExpect(status().isOk());
        given(imageStorage.load("club/banners/3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp"))
                .willReturn(java.util.Optional.of(new byte[] {1}));
        mockMvc.perform(get("/api/images/club/banners/3f2b6c1e-5d4a-4b7e-9a1c-2e8f0d6b7c9a.webp"))
                .andExpect(status().isOk());
        mockMvc.perform(multipart("/api/clubs/images")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/clubs/requests/1/approve").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/clubs/requests/1/approve").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(adminClubCommandService).approve(1L);
    }

    @Test
    void 내_포인트_API는_로그인이_필요하다() throws Exception {
        mockMvc.perform(get("/api/points/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/points/me/histories")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/points/me").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk());
    }

    @Test
    void 동글맵_신고는_로그인이_필요하고_장소_숨김은_관리자만_가능하다() throws Exception {
        mockMvc.perform(post("/api/places/1/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"CLOSED\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/places/1/hide")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/admin/places/1/hide").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/places/1/unhide").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(placeReportCommandService, adminPlaceCommandService);

        mockMvc.perform(post("/api/admin/places/1/hide").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(adminPlaceCommandService).hide(1L);
    }

    @Test
    void 정지_회원은_기존_토큰으로도_요청할_수_없고_정지_내용을_받는다() throws Exception {
        org.mockito.BDDMockito.given(memberAccessGuard.findRestriction(1L))
                .willReturn(java.util.Optional.of(new com.donggree.global.auth.AccessRestriction(
                        java.time.LocalDateTime.of(2026, 12, 13, 10, 0), 30, true)));

        mockMvc.perform(get("/api/places").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH403_2"))
                .andExpect(jsonPath("$.result.days").value(30))
                .andExpect(jsonPath("$.result.byReport").value(true))
                .andExpect(jsonPath("$.result.suspendedUntil").exists());
        verifyNoInteractions(placeQueryService);
    }

    @Test
    void 리뷰_목록은_비로그인도_조회하고_리뷰_쓰기는_로그인이_필요하며_리뷰_숨김은_관리자만_가능하다() throws Exception {
        given(placeReviewQueryService.getReviews(
                        org.mockito.ArgumentMatchers.isNull(),
                        org.mockito.ArgumentMatchers.eq(1L),
                        org.mockito.ArgumentMatchers.isNull()))
                .willReturn(new com.donggree.place.internal.application.readmodel.PlaceReviewPageReadModel(
                        java.util.List.of(), null, null));
        mockMvc.perform(get("/api/places/1/reviews"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.myReview").isEmpty());
        mockMvc.perform(post("/api/places/1/reviews")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"content\":\"짜장면이 맛있고 양이 많아요\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/places/1/reviews/2")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":4,\"content\":\"짜장면이 맛있고 양이 많아요\"}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete(
                        "/api/places/1/reviews/2"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/places/1/reviews/2/reports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"SPAM\"}"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(reviewReportCommandService);
        // 로그인 회원은 요청 파라미터와 무관하게 검증한 JWT의 ID로 조회한다.
        given(placeReviewQueryService.getReviews(1L, 1L, null))
                .willReturn(new com.donggree.place.internal.application.readmodel.PlaceReviewPageReadModel(
                        java.util.List.of(), null, null));
        mockMvc.perform(get("/api/places/1/reviews").param("memberId", "2").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.result.myReview").isEmpty());
        org.mockito.Mockito.verify(placeReviewQueryService).getReviews(1L, 1L, null);
        org.mockito.Mockito.verify(placeReviewQueryService, org.mockito.Mockito.never())
                .getReviews(2L, 1L, null);
        mockMvc.perform(post("/api/admin/reviews/1/hide").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(placeReviewCommandService, adminReviewCommandService);

        mockMvc.perform(post("/api/admin/reviews/1/unhide").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(adminReviewCommandService).show(1L);
    }

    // 읽기를 연 것이 쓰기까지 열어버리지 않았는지 확인한다. (쓰기는 /api/admin/faqs)
    @Test
    void FAQ_등록은_인증_없이_접근할_수_없다() throws Exception {
        mockMvc.perform(post("/api/admin/faqs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"제목\",\"content\":\"본문\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void 관리자_경로는_STUDENT_권한이면_403을_반환한다() throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("STUDENT")))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"STAFF", "EXTERNAL"})
    void 관리자_경로는_교직원_외부인_권한이면_403을_반환한다(String role) throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/protected").header("Authorization", bearer(role)))
                .andExpect(status().isOk());
    }

    @Test
    void 승인된_교직원은_과목_졸업요건_조회_FAQ_작성_수정_PDF_테스트만_쓴다() throws Exception {
        given(memberAccessGuard.isApprovedStaff(1L)).willReturn(true);
        for (String uri : new String[] {
            "/api/admin/course-classifications",
            "/api/admin/area-types",
            "/api/admin/colleges",
            "/api/admin/departments",
            "/api/admin/rule-types",
            "/api/admin/graduation-rules",
            "/api/admin/requirement-sets"
        }) {
            mockMvc.perform(get(uri).header("Authorization", bearer("STAFF"))).andExpect(status().isOk());
        }
        String faq = "{\"tag\":\"SERVICE\",\"title\":\"제목\",\"content\":\"본문\"}";
        mockMvc.perform(post("/api/admin/faqs")
                        .header("Authorization", bearer("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(faq))
                .andExpect(status().isOk());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put("/api/admin/faqs/3")
                        .header("Authorization", bearer("STAFF"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(faq))
                .andExpect(status().isOk());
        given(graduationQueryService.preview(any()))
                .willReturn(new com.donggree.graduation.internal.application.readmodel.ReportPreviewReadModel(
                        new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel(
                                new com.donggree.graduation.internal.application.readmodel.GraduationReportReadModel
                                        .Summary(0, 0, 130, 130, java.math.BigDecimal.ZERO, false, java.util.List.of()),
                                java.util.List.of(),
                                false,
                                null),
                        java.util.Map.of()));
        mockMvc.perform(multipart("/api/admin/reports/preview")
                        .file("file", new byte[] {1})
                        .header("Authorization", bearer("STAFF")))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(faqCommandService).create(any());
        org.mockito.Mockito.verify(faqCommandService).update(org.mockito.ArgumentMatchers.eq(3L), any());
    }

    @Test
    void 승인된_교직원도_저장_FAQ_삭제_신고_회원_동아리_관리는_쓸_수_없다() throws Exception {
        given(memberAccessGuard.isApprovedStaff(1L)).willReturn(true);
        String staff = bearer("STAFF");
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/admin/faqs/3")
                        .header("Authorization", staff))
                .andExpect(status().isForbidden());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/admin/course-classifications")
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isForbidden());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(
                                "/api/admin/graduation-rules")
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/requirement-sets")
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());
        for (String uri : new String[] {
            "/api/admin/reports/places",
            "/api/admin/reports/reviews",
            "/api/admin/members",
            "/api/admin/clubs",
            "/api/admin/places"
        }) {
            mockMvc.perform(get(uri).header("Authorization", staff)).andExpect(status().isForbidden());
        }
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch(
                                "/api/admin/clubs/1/hidden")
                        .header("Authorization", staff)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hidden\":true}"))
                .andExpect(status().isForbidden());
        org.mockito.Mockito.verifyNoInteractions(
                faqCommandService,
                adminReportQueryService,
                adminMemberService,
                adminClubQueryService,
                adminClubVisibilityService);
    }

    @ParameterizedTest
    @ValueSource(strings = {"STAFF", "EXTERNAL", "STUDENT"})
    void 승인_전_교직원과_외부인_학생은_교직원에게_연_관리자_기능도_쓸_수_없다(String role) throws Exception {
        given(memberAccessGuard.isApprovedStaff(1L)).willReturn(false);
        mockMvc.perform(get("/api/admin/course-classifications").header("Authorization", bearer(role)))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/admin/faqs")
                        .header("Authorization", bearer(role))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tag\":\"SERVICE\",\"title\":\"제목\",\"content\":\"본문\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(multipart("/api/admin/reports/preview")
                        .file("file", new byte[] {1})
                        .header("Authorization", bearer(role)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(faqCommandService, transcriptPreviewService);
    }

    @Test
    void 교직원_승인_표시가_있어도_학생_외부인_토큰은_교직원으로_보지_않는다() throws Exception {
        given(memberAccessGuard.isApprovedStaff(1L)).willReturn(true);
        mockMvc.perform(get("/api/admin/course-classifications").header("Authorization", bearer("EXTERNAL")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/admin/course-classifications").header("Authorization", bearerWithoutRole()))
                .andExpect(status().isForbidden());
    }

    @Test
    void 관리자_경로는_배포_전_발급된_ADMIN_토큰을_SUPER_ADMIN으로_보고_접근시킨다() throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void 관리자_경로는_SUPER_ADMIN_권한이면_역할_계층에_의해_접근할_수_있다() throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearer("SUPER_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void role이_없는_토큰도_일반_보호_엔드포인트는_접근할_수_있다() throws Exception {
        mockMvc.perform(get("/api/protected").header("Authorization", bearerWithoutRole()))
                .andExpect(status().isOk());
    }

    @Test
    void role이_없는_토큰은_관리자_경로에_접근할_수_없다() throws Exception {
        mockMvc.perform(get("/api/admin/ping").header("Authorization", bearerWithoutRole()))
                .andExpect(status().isForbidden());
    }

    @Test
    void 추리게임_비회원_경로는_로그인_없이_쓰고_회원_제출은_여전히_로그인이_필요하다() throws Exception {
        given(mysteryGuestService.today(org.mockito.ArgumentMatchers.isNull()))
                .willReturn(new com.donggree.mystery.internal.application.readmodel.MysteryGuestReadModel(
                        new com.donggree.mystery.internal.application.readmodel.MysteryTodayReadModel(
                                java.time.LocalDate.of(2026, 11, 29),
                                java.time.Instant.parse("2026-11-29T15:00:00Z"),
                                "NOT_STARTED",
                                java.util.List.of(),
                                java.util.List.of(),
                                java.util.List.of(),
                                java.util.List.of(),
                                null,
                                null),
                        "t"));
        mockMvc.perform(post("/api/games/mystery/guest/today")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/games/mystery/today/guesses")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/games/mystery/guest/today")).andExpect(status().isUnauthorized());
    }

    @Test
    void 만다라트_조회와_저장은_인증이_필요하다() throws Exception {
        mockMvc.perform(get("/api/mandalart/2027")).andExpect(status().isUnauthorized());
        mockMvc.perform(put("/api/mandalart/2027")).andExpect(status().isUnauthorized());
    }
}
