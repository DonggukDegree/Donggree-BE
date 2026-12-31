package com.donggree.user.internal.presentation.dto;

import com.donggree.user.internal.domain.enums.SocialProvider;
import java.util.UUID;

public record SocialFlowResponse(
        UUID version,
        SocialProvider target,
        SocialProvider verifyWith,
        boolean management,
        boolean removal,
        boolean signup,
        boolean awaitingNaverLink) {}
