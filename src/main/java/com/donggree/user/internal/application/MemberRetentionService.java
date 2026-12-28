package com.donggree.user.internal.application;

import com.donggree.user.internal.domain.MemberRepository;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 탈퇴 당시 모든 소셜 계정의 식별자는 재가입을 통한 정지 회피를 막기 위해 탈퇴 후 1년만 보관한다.
 * 이름·이메일 등은 탈퇴 즉시 비우므로, 회원번호까지 파기하면 남은 신고·정지 기록은 비식별 상태가 된다.
 */
@Service
@RequiredArgsConstructor
public class MemberRetentionService {

    static final int OAUTH_ID_RETENTION_YEARS = 1;

    private final MemberRepository memberRepository;
    private final com.donggree.user.internal.domain.SocialAccountRepository accounts;

    /** @return 파기한 소셜 식별자 수 */
    @Transactional
    public int purgeExpiredOauthIds(LocalDateTime now) {
        return accounts.purge(now)
                + memberRepository.anonymizeOauthIdsWithdrawnBefore(now.minusYears(OAUTH_ID_RETENTION_YEARS));
    }
}
