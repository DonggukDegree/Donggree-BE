package com.donggree.place.internal.application.readmodel;

import java.time.LocalDateTime;

/** 사이트맵에 올릴 숨기지 않은 장소. 마지막 수정 시각은 장소 행이 마지막으로 바뀐 시각이다. */
public record PlaceSitemapEntryReadModel(Long id, LocalDateTime updatedAt) {}
