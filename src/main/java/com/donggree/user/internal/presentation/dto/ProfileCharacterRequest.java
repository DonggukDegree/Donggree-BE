package com.donggree.user.internal.presentation.dto;

import com.donggree.user.ProfileCharacter;
import jakarta.validation.constraints.NotNull;

public record ProfileCharacterRequest(@NotNull ProfileCharacter character) {}
