package com.donggree.mystery.internal.presentation.dto;

import jakarta.validation.constraints.Size;

/** @param progressToken 브라우저에 보관한 이전 진행 토큰. 없으면 새로 시작한다. */
public record MysteryGuestTodayRequest(@Size(max = 20000) String progressToken) {}
