package com.donggree.user.internal.presentation.dto;

import com.donggree.user.internal.domain.enums.SocialProvider;
import jakarta.validation.constraints.NotNull;

public record SocialManageRequest(
        @NotNull SocialProvider target, @NotNull SocialProvider verifyWith, boolean removal) {}
