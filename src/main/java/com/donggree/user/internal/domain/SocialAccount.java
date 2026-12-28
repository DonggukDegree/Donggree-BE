package com.donggree.user.internal.domain;

import com.donggree.user.internal.domain.enums.SocialProvider;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Entity
@Table(name = "social_account")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SocialAccount {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(length = 16, nullable = false)
    private SocialProvider provider;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false)
    private LocalDateTime connectedAt;

    public SocialAccount(Long memberId, SocialIdentity identity) {
        this.memberId = java.util.Objects.requireNonNull(memberId);
        provider = identity.provider();
        subject = identity.subject();
        connectedAt = LocalDateTime.now();
    }

    public boolean matches(SocialIdentity identity) {
        return provider == identity.provider() && subject.equals(identity.subject());
    }
}
