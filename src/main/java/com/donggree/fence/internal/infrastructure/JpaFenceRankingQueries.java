package com.donggree.fence.internal.infrastructure;

import com.donggree.fence.internal.application.FenceRankingQueries;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 크기별 최고 기록 열을 골라 보유자 수·더 빠른 기록 수를 센다. 열 이름은 크기 상수로만 고르고 입력값을 끼워 넣지 않는다. */
@Component
@RequiredArgsConstructor
public class JpaFenceRankingQueries implements FenceRankingQueries {
    private final EntityManager entityManager;

    private static String field(int size) {
        return switch (size) {
            case 5 -> "bestSeconds5";
            case 7 -> "bestSeconds7";
            case 10 -> "bestSeconds10";
            default -> throw new IllegalArgumentException("지원하지 않는 판 크기: " + size);
        };
    }

    @Override
    public long holders(int size) {
        return entityManager
                .createQuery("SELECT count(p) FROM FencePlayer p WHERE p." + field(size) + " IS NOT NULL", Long.class)
                .getSingleResult();
    }

    @Override
    public long fasterThan(int size, int seconds) {
        return entityManager
                .createQuery("SELECT count(p) FROM FencePlayer p WHERE p." + field(size) + " < :seconds", Long.class)
                .setParameter("seconds", seconds)
                .getSingleResult();
    }
}
