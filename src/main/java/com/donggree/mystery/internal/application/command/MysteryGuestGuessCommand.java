package com.donggree.mystery.internal.application.command;

import com.donggree.mystery.internal.domain.MysteryData.Guess;
import java.time.LocalDate;

/** @param progressToken 이전 진행 토큰. 첫 추리면 null */
public record MysteryGuestGuessCommand(LocalDate gameDate, String progressToken, Guess guess) {}
