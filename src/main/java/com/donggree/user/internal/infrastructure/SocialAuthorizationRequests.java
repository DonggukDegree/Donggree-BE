package com.donggree.user.internal.infrastructure;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.stereotype.Component;

/** Spring이 검증하는 state와 같은 요청에 인증 목적을 묶는다. 일반 로그인은 이전 연결 절차를 이어받지 않는다. */
@Component
public class SocialAuthorizationRequests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {
    private final HttpSessionOAuth2AuthorizationRequestRepository delegate =
            new HttpSessionOAuth2AuthorizationRequestRepository();

    public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
        return delegate.loadAuthorizationRequest(request);
    }

    public void saveAuthorizationRequest(
            OAuth2AuthorizationRequest auth, HttpServletRequest req, HttpServletResponse res) {
        if (auth != null) {
            var session = req.getSession();
            if ("1".equals(req.getParameter("social"))) {
                Object flow = session.getAttribute(SocialFlow.KEY);
                auth = OAuth2AuthorizationRequest.from(auth)
                        .attributes(a -> a.put(
                                SocialFlow.KEY,
                                flow instanceof SocialFlow pending
                                        ? pending.version().toString()
                                        : "expired"))
                        .build();
            } else session.removeAttribute(SocialFlow.KEY);
        }
        delegate.saveAuthorizationRequest(auth, req, res);
    }

    public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest req, HttpServletResponse res) {
        var session = req.getSession(false);
        if (session == null) return null;
        synchronized (session) {
            var auth = delegate.removeAuthorizationRequest(req, res);
            if (auth == null) return null;
            String id = auth.getAttribute("registration_id");
            if (!req.getRequestURI().equals(req.getContextPath() + "/oauth/callback/" + id)) return null;
            String version = auth.getAttribute(SocialFlow.KEY);
            if (version != null) {
                req.setAttribute(SocialFlow.KEY, version);
                req.setAttribute(com.donggree.global.metrics.OperationMetricsContext.REAUTH, true);
            }
            return auth;
        }
    }
}
