package com.donggree.user.internal.domain;

import com.donggree.user.internal.domain.enums.SocialProvider;

public record SocialIdentity(SocialProvider provider, String subject, String email) {
    public SocialIdentity {
        if (provider == null || subject == null || subject.isBlank() || subject.length() > 255)
            throw new IllegalArgumentException("소셜 계정 식별값이 없습니다.");
    }

    @Override
    public String toString() {
        return provider.name();
    }
}
