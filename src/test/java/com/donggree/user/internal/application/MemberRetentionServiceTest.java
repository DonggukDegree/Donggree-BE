package com.donggree.user.internal.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.donggree.user.internal.domain.MemberRepository;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MemberRetentionServiceTest {

    @InjectMocks
    private MemberRetentionService service;

    @Mock
    private com.donggree.user.internal.domain.SocialAccountRepository accounts;

    @Mock
    private MemberRepository memberRepository;

    @Test
    void 탈퇴_후_1년이_지난_회원의_카카오_회원번호를_파기한다() {
        LocalDateTime now = LocalDateTime.of(2026, 12, 7, 3, 40);
        given(memberRepository.anonymizeOauthIdsWithdrawnBefore(LocalDateTime.of(2025, 12, 7, 3, 40)))
                .willReturn(2);

        assertThat(service.purgeExpiredOauthIds(now)).isEqualTo(2);
    }
}
