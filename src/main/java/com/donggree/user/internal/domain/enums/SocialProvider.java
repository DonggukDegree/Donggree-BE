package com.donggree.user.internal.domain.enums;

public enum SocialProvider {
    KAKAO,
    GOOGLE,
    NAVER;

    public String key() {
        return name().toLowerCase(java.util.Locale.ROOT);
    }
}
