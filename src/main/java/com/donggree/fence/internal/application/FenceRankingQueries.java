package com.donggree.fence.internal.application;

/** 크기별 최고 기록 순위 집계 포트. 구현은 인프라에서 조회 쿼리로 제공한다. */
public interface FenceRankingQueries {
    /** 해당 크기 최고 기록이 있는 회원 수. */
    long holders(int size);

    /** 해당 크기 최고 기록이 seconds보다 빠른 회원 수. */
    long fasterThan(int size, int seconds);
}
