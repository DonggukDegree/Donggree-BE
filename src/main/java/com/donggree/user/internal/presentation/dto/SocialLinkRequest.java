package com.donggree.user.internal.presentation.dto;

import com.donggree.user.internal.domain.enums.SocialProvider;
import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record SocialLinkRequest(@NotNull UUID version, @NotNull SocialProvider verifyWith) {}
