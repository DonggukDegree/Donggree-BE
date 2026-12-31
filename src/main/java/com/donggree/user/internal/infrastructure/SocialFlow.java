package com.donggree.user.internal.infrastructure;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.internal.application.exception.AuthErrorCode;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.SocialProvider;
import jakarta.servlet.http.HttpSession;
import java.time.Instant;
import java.util.UUID;

/** 서버 세션에만 보관한다. 화면에서 전달한 버전과 목적이 모두 맞아야 한 번 소비된다. */
public record SocialFlow(
        UUID version,
        Instant expires,
        Long owner,
        SocialProvider target,
        SocialProvider verifyWith,
        SocialIdentity proof,
        SocialIdentity candidate,
        Long removeId,
        boolean management) {
    public static final String KEY = SocialFlow.class.getName();

    public static SocialFlow signup(SocialIdentity candidate) {
        return new SocialFlow(
                UUID.randomUUID(),
                Instant.now().plusSeconds(600),
                null,
                candidate.provider(),
                null,
                null,
                candidate,
                null,
                false);
    }

    public static SocialFlow manage(Long owner, SocialProvider target, SocialProvider verifyWith, Long removeId) {
        if (owner == null || target == verifyWith) throw invalid();
        return new SocialFlow(
                UUID.randomUUID(),
                Instant.now().plusSeconds(600),
                owner,
                target,
                verifyWith,
                null,
                null,
                removeId,
                true);
    }

    public SocialFlow link(SocialProvider verifyWith) {
        if (!signupPending() || target == verifyWith) throw invalid();
        return new SocialFlow(UUID.randomUUID(), expires, null, target, verifyWith, null, candidate, null, false);
    }

    public boolean signupPending() {
        return verifyWith == null;
    }

    public boolean ready() {
        return proof != null && (candidate != null || removeId != null);
    }

    public boolean awaitingNaverLink() {
        return management && target == SocialProvider.NAVER && proof != null && !ready();
    }

    public SocialProvider next() {
        if (ready() || signupPending()) throw invalid();
        return proof == null ? verifyWith : target;
    }

    public SocialFlow authenticated(SocialIdentity identity, Long memberId) {
        if (next() != identity.provider() || memberId == null || (owner != null && !owner.equals(memberId)))
            throw invalid();
        return new SocialFlow(
                UUID.randomUUID(),
                expires,
                memberId,
                target,
                verifyWith,
                proof == null ? identity : proof,
                proof == null ? candidate : identity,
                removeId,
                management);
    }

    public static SocialFlow current(HttpSession session) {
        if (session.getAttribute(KEY) instanceof SocialFlow flow && flow.expires.isAfter(Instant.now())) return flow;
        throw invalid();
    }

    public static SocialFlow take(HttpSession session, UUID version) {
        synchronized (session) {
            SocialFlow flow = current(session);
            if (!flow.version.equals(version)) throw invalid();
            session.removeAttribute(KEY);
            return flow;
        }
    }

    public void save(HttpSession session) {
        session.setAttribute(KEY, this);
    }

    public static GeneralException invalid() {
        return new GeneralException(AuthErrorCode.EXPIRED_SOCIAL_FLOW);
    }
}
