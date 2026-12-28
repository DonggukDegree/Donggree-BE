package com.donggree.user.internal.infrastructure;

import static com.donggree.user.internal.domain.enums.SocialProvider.*;
import static org.assertj.core.api.Assertions.*;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.user.internal.domain.SocialIdentity;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class SocialFlowTest {
    private final SocialIdentity google = new SocialIdentity(GOOGLE, "111", null);
    private final SocialIdentity kakao = new SocialIdentity(KAKAO, "222", null);

    @Test
    void 가입_도중_기존_수단을_확인해야_연결된다() {
        var signup = SocialFlow.signup(google);
        assertThat(signup.ready()).isFalse();
        assertThatThrownBy(() -> signup.link(GOOGLE)).isInstanceOf(GeneralException.class);
        var flow = signup.link(KAKAO);
        assertThatThrownBy(() -> flow.authenticated(google, 3L)).isInstanceOf(GeneralException.class);
        var finalStep = flow.authenticated(kakao, 3L);
        assertThat(finalStep.ready()).isTrue();
        assertThat(finalStep.owner()).isEqualTo(3L);
        assertThat(finalStep.candidate()).isEqualTo(google);
    }

    @Test
    void 마이페이지에서는_다른_회원으로_바꾸거나_한번_더_확인할_수_없다() {
        var flow = SocialFlow.manage(3L, GOOGLE, KAKAO, null);
        assertThatThrownBy(() -> flow.authenticated(kakao, 4L)).isInstanceOf(GeneralException.class);
        var next = flow.authenticated(kakao, 3L);
        assertThat(next.ready()).isFalse();
        var ready = next.authenticated(google, 3L);
        var session = new MockHttpSession();
        ready.save(session);
        assertThatThrownBy(() -> SocialFlow.take(session, UUID.randomUUID())).isInstanceOf(GeneralException.class);
        assertThat(SocialFlow.take(session, ready.version())).isSameAs(ready);
        assertThatThrownBy(() -> SocialFlow.take(session, ready.version())).isInstanceOf(GeneralException.class);
    }

    @Test
    void 만료된_세션은_재사용할_수_없다() {
        var session = new MockHttpSession();
        new SocialFlow(UUID.randomUUID(), java.time.Instant.EPOCH, null, GOOGLE, null, null, google, null, false)
                .save(session);
        assertThatThrownBy(() -> SocialFlow.current(session)).isInstanceOf(GeneralException.class);
    }
}
