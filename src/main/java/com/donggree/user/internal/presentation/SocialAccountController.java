package com.donggree.user.internal.presentation;

import com.donggree.global.apiPayload.ApiResponse;
import com.donggree.global.apiPayload.code.GeneralSuccessCode;
import com.donggree.global.auth.LoginMemberId;
import com.donggree.global.config.FeatureFlags;
import com.donggree.global.metrics.OperationMetricsContext;
import com.donggree.user.internal.application.SocialAccountService;
import com.donggree.user.internal.domain.enums.SocialProvider;
import com.donggree.user.internal.infrastructure.OAuthSuccessHandler;
import com.donggree.user.internal.infrastructure.SocialFlow;
import com.donggree.user.internal.presentation.dto.OnboardingRequest;
import com.donggree.user.internal.presentation.dto.SocialFlowResponse;
import com.donggree.user.internal.presentation.dto.SocialLinkRequest;
import com.donggree.user.internal.presentation.dto.SocialManageRequest;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "app.features", name = "social-login", havingValue = "true")
public class SocialAccountController {
    private final SocialAccountService accounts;
    private final OAuthSuccessHandler sessions;
    private final FeatureFlags features;

    @GetMapping("/api/users/me/social-accounts")
    public ApiResponse<List<SocialProvider>> providers(@LoginMemberId Long id) {
        return ApiResponse.onSuccess(GeneralSuccessCode.OK, accounts.providers(id));
    }

    @GetMapping("/auth/social/status")
    public ApiResponse<SocialFlowResponse> status(HttpSession session) {
        var flow = SocialFlow.current(session);
        if (!flow.signupPending() && !flow.ready() && !flow.awaitingNaverLink()) throw SocialFlow.invalid();
        return ApiResponse.onSuccess(
                GeneralSuccessCode.OK,
                new SocialFlowResponse(
                        flow.version(),
                        flow.target(),
                        flow.verifyWith(),
                        flow.management(),
                        flow.removeId() != null,
                        flow.signupPending(),
                        flow.awaitingNaverLink()));
    }

    @PostMapping("/api/users/me/social-accounts/start")
    public ApiResponse<Void> start(
            @LoginMemberId Long id, @RequestBody @Valid SocialManageRequest body, HttpSession session) {
        check(body.verifyWith());
        check(body.target());
        var current = accounts.providers(id);
        if (!current.contains(body.verifyWith()) || current.contains(body.target()) != body.removal())
            throw SocialFlow.invalid();
        SocialFlow.manage(
                        id,
                        body.target(),
                        body.verifyWith(),
                        body.removal() ? accounts.removalId(id, body.target()) : null)
                .save(session);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @PostMapping("/auth/social/link")
    public ApiResponse<Void> link(@RequestBody @Valid SocialLinkRequest body, HttpSession session) {
        check(body.verifyWith());
        SocialFlow.take(session, body.version()).link(body.verifyWith()).save(session);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @PostMapping("/auth/social/signup")
    public ApiResponse<Void> signup(
            @RequestHeader("X-Social-Version") UUID version,
            @RequestParam(name = "createSeparate", defaultValue = "false") boolean createSeparate,
            @RequestBody @Valid OnboardingRequest body,
            HttpServletRequest req,
            HttpServletResponse res) {
        var session = req.getSession();
        synchronized (session) {
            var flow = SocialFlow.current(session);
            if (!flow.signupPending() || !version.equals(flow.version())) throw SocialFlow.invalid();
            req.setAttribute(OperationMetricsContext.PROVIDER, flow.target().key());
            check(flow.target());
            var member = accounts.signup(flow.candidate(), body.toCommand(), createSeparate);
            session.removeAttribute(SocialFlow.KEY);
            sessions.issue(req, res, member, flow.candidate());
        }
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @PostMapping("/auth/social/confirm")
    public ApiResponse<Void> confirm(
            @RequestHeader("X-Social-Version") UUID version,
            @LoginMemberId(required = false) Long id,
            HttpServletRequest req,
            HttpServletResponse res) {
        var flow = SocialFlow.take(req.getSession(), version);
        if (!flow.ready() || (flow.management() && !flow.owner().equals(id))) throw SocialFlow.invalid();
        check(flow.target());
        req.setAttribute(OperationMetricsContext.PROVIDER, flow.target().key());
        req.setAttribute(
                OperationMetricsContext.SOCIAL_OPERATION, flow.removeId() == null ? "social_link" : "social_unlink");
        check(flow.verifyWith());
        var member = accounts.confirm(flow.owner(), flow.proof(), flow.target(), flow.candidate(), flow.removeId());
        sessions.issue(req, res, member, flow.proof());
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    @PostMapping("/auth/social/cancel")
    public ApiResponse<Void> cancel(@RequestHeader("X-Social-Version") UUID version, HttpSession session) {
        SocialFlow.take(session, version);
        return ApiResponse.onSuccess(GeneralSuccessCode.OK);
    }

    private void check(SocialProvider provider) {
        if (!features.isEnabled("social-writes")
                || (provider != SocialProvider.KAKAO && !features.isEnabled(provider.key() + "-login")))
            throw SocialFlow.invalid();
    }
}
