package com.donggree.user.internal.domain;

import com.donggree.user.internal.domain.enums.SocialProvider;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SocialAccountRepository extends JpaRepository<SocialAccount, Long> {
    Optional<SocialAccount> findByProviderAndSubject(SocialProvider provider, String subject);

    List<SocialAccount> findAllByMemberIdOrderById(Long memberId);

    void deleteAllByMemberId(Long memberId);

    @Modifying
    @Query(
            value =
                    """
        INSERT INTO withdrawn_social_account(provider,subject,suspended_until,expires_at)
        SELECT a.provider,a.subject,m.suspended_until,:expiry
        FROM social_account a JOIN member m ON a.member_id=m.id WHERE m.id=:id
        ON CONFLICT(provider,subject) DO UPDATE SET
            suspended_until=excluded.suspended_until, expires_at=excluded.expires_at
        """,
            nativeQuery = true)
    int retainForRestriction(@Param("id") Long id, @Param("expiry") LocalDateTime expiry);

    @Query(
            value =
                    """
        SELECT EXISTS(SELECT 1 FROM withdrawn_social_account
        WHERE provider=:provider AND subject=:subject AND suspended_until>:now AND expires_at>:now)
        """,
            nativeQuery = true)
    boolean restricted(
            @Param("provider") String provider, @Param("subject") String subject, @Param("now") LocalDateTime now);

    @Modifying
    @Query(value = "DELETE FROM withdrawn_social_account WHERE expires_at<=:now", nativeQuery = true)
    int purge(@Param("now") LocalDateTime now);
}
