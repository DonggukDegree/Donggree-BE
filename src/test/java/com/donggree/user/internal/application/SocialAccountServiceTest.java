package com.donggree.user.internal.application;

import static com.donggree.user.internal.domain.enums.SocialProvider.*;
import static org.assertj.core.api.Assertions.*;

import com.donggree.global.apiPayload.exception.GeneralException;
import com.donggree.global.config.FeatureFlags;
import com.donggree.global.config.JpaAuditingConfig;
import com.donggree.global.config.QueryDslConfig;
import com.donggree.user.internal.application.command.OnboardingCommand;
import com.donggree.user.internal.application.exception.AuthErrorCode;
import com.donggree.user.internal.domain.MemberRepository;
import com.donggree.user.internal.domain.SocialAccountRepository;
import com.donggree.user.internal.domain.SocialIdentity;
import com.donggree.user.internal.domain.enums.MemberType;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@DataJpaTest
@Import({
    SocialAccountService.class,
    UserCommandService.class,
    MemberRetentionService.class,
    JpaAuditingConfig.class,
    QueryDslConfig.class
})
class SocialAccountServiceTest {
    @Autowired
    SocialAccountService social;

    @Autowired
    UserCommandService users;

    @Autowired
    MemberRepository members;

    @Autowired
    SocialAccountRepository accounts;

    @Autowired
    MemberRetentionService retention;

    @MockitoBean
    SchoolEmailMailQueue queue;

    @MockitoBean
    SchoolEmailVerificationStore verifications;

    @MockitoBean
    FeatureFlags flags;

    final SocialIdentity kakao = new SocialIdentity(KAKAO, "111", null);
    final SocialIdentity google = new SocialIdentity(GOOGLE, "111", null);
    final SocialIdentity naver = new SocialIdentity(NAVER, "333", null);
    final OnboardingCommand form = new OnboardingCommand(MemberType.STUDENT, "2026123456", "테스트", null);

    @Test
    void 세션_발급_직전에_연결이_해제되면_저장하지_않는다() {
        var member = social.signup(kakao, form, false);
        Long id = member.getId();
        social.confirm(id, kakao, GOOGLE, google, null);
        social.confirm(id, kakao, GOOGLE, null, social.removalId(id, GOOGLE));
        assertThatThrownBy(() -> social.saveSession(id, google, "unused")).isInstanceOf(GeneralException.class);
        assertThat(member.getRefreshToken()).isNull();
    }

    @Test
    void 세_수단은_한_회원으로_로그인하고_해제한_수단은_접근할_수_없다() {
        org.mockito.Mockito.when(flags.isEnabled("social-login")).thenReturn(true);
        org.mockito.Mockito.when(flags.isEnabled("social-writes")).thenReturn(true);
        assertThat(social.login(kakao)).isEmpty();
        var owner = social.signup(kakao, form, false);
        Long id = owner.getId();
        social.confirm(id, kakao, GOOGLE, google, null);
        social.confirm(id, google, NAVER, naver, null);
        assertThat(social.login(naver).orElseThrow().getId()).isEqualTo(id);
        assertThat(social.login(google).orElseThrow().getId()).isEqualTo(id);
        social.confirm(id, google, KAKAO, null, social.removalId(id, KAKAO));
        assertThat(social.login(kakao)).isEmpty();
        assertThat(social.providers(id)).containsExactly(GOOGLE, NAVER);
        assertThat(owner.getOauthId()).isNull();
    }

    @Test
    void 학생의_학번과_이름이_모두_같으면_가입_전에_멈춘다() {
        social.signup(kakao, form, false);
        var same = new OnboardingCommand(MemberType.STUDENT, form.studentId(), " 테스트 ", null);
        assertThatThrownBy(() -> social.signup(google, same, false))
                .isInstanceOfSatisfying(
                        GeneralException.class, e -> assertThat(e.getCode()).isEqualTo(AuthErrorCode.SIGNUP_MATCH));
        assertThat(accounts.findByProviderAndSubject(GOOGLE, google.subject())).isEmpty();
    }

    @Test
    void 학번이나_이름만_같거나_외부인이면_안내_없이_가입한다() {
        social.signup(kakao, form, false);
        var otherName = new OnboardingCommand(MemberType.STUDENT, form.studentId(), "동그리", null);
        var otherId = new OnboardingCommand(MemberType.STUDENT, "2026000002", form.name(), null);
        var external = new OnboardingCommand(MemberType.EXTERNAL, form.studentId(), form.name(), null);
        social.signup(google, otherName, false);
        social.signup(naver, otherId, false);
        social.signup(new SocialIdentity(GOOGLE, "other", null), external, false);
    }

    @Test
    void 다른_회원_소유의_식별값은_같은_학번과_이름이어도_연결되지_않는다() {
        Long id = social.signup(kakao, form, false).getId();
        social.signup(google, form, true);
        assertThatThrownBy(() -> social.confirm(id, kakao, GOOGLE, google, null))
                .isInstanceOf(GeneralException.class);
    }

    @Test
    void 본인_수단_하나로_마지막_연결을_해제할_수_없다() {
        Long id = social.signup(kakao, form, false).getId();
        Long row = social.removalId(id, KAKAO);
        assertThatThrownBy(() -> social.confirm(id, kakao, KAKAO, null, row)).isInstanceOf(GeneralException.class);
    }

    @Test
    void 탈퇴한_회원의_다른_연결과_이전_기록은_복구하지_않는다() {
        Long id = social.signup(kakao, form, false).getId();
        social.confirm(id, kakao, NAVER, naver, null);
        users.deleteUser(id);
        members.flush();
        assertThat(social.providers(id)).isEmpty();
        var fresh = social.signup(naver, form, false);
        assertThat(fresh.getId()).isNotEqualTo(id);
        assertThat(social.providers(fresh.getId())).containsExactly(NAVER);
    }

    @Test
    void 탈퇴시_모든_수단의_정지_이력을_보관하고_일년_뒤_파기한다() {
        var member = social.signup(kakao, form, false);
        social.confirm(member.getId(), kakao, GOOGLE, google, null);
        member.suspendUntil(LocalDateTime.now().plusDays(3));
        members.flush();
        users.deleteUser(member.getId());
        members.flush();
        for (String provider : java.util.List.of("KAKAO", "GOOGLE")) {
            assertThat(accounts.restricted(provider, "111", LocalDateTime.now()))
                    .isTrue();
        }
        retention.purgeExpiredOauthIds(LocalDateTime.now().plusYears(1).plusDays(1));
        assertThat(accounts.restricted("GOOGLE", "111", LocalDateTime.now())).isFalse();
    }
}
