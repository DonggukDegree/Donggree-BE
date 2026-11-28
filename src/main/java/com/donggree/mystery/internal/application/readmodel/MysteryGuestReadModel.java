package com.donggree.mystery.internal.application.readmodel;

/** 비회원 오늘의 사건(통계 없음)과 다음 요청에 그대로 보낼 진행 토큰. */
public record MysteryGuestReadModel(MysteryTodayReadModel today, String progressToken) {}
