package com.donggree.club.internal.application.readmodel;

import java.time.LocalDateTime;

/** 사이트맵 한 줄: 동아리 주소(/clubs/{id})와 정보를 마지막으로 바꾼 시각. */
public record ClubSitemapEntryReadModel(Long id, LocalDateTime updatedAt) {}
