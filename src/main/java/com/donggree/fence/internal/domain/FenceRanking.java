package com.donggree.fence.internal.domain;

/**
 * 크기별 최고 기록의 상위 퍼센트. 같은 크기 기록 보유자 중 나보다 빠른 사람 수 + 1을 순위로 보고 올림한다(동률은 같은 순위).
 *
 * <p>보유자가 너무 적으면 숫자가 의미 없으므로 계산하지 않는다.
 */
public final class FenceRanking {
    /** 상위 퍼센트를 보여줄 최소 기록 보유자 수. */
    public static final int MIN_HOLDERS = 5;

    private FenceRanking() {}

    /** @return 1~100, 계산하지 않으면 null */
    public static Integer topPercent(long fasterCount, long holders) {
        if (holders < MIN_HOLDERS || fasterCount < 0 || fasterCount >= holders) return null;
        long rank = fasterCount + 1;
        return (int) Math.max(1, Math.min(100, (rank * 100 + holders - 1) / holders));
    }
}
