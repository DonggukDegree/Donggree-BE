package com.donggree.fence.internal.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 회원별 울타리치기 누적 통계. 판 자체와 판별 기록은 저장하지 않는다.
 *
 * <p>스트릭은 하루에 어떤 판이든 하나 이상 완성한 날이 이어진 일수다. 최고 기록은 힌트 없이 완성한 판의 풀이 시간만 크기별로 남긴다.
 */
@Entity
@Table(name = "fence_player")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FencePlayer {
    @Id
    @Column(name = "member_id")
    private Long memberId;

    @Column(name = "last_solved_date")
    private LocalDate lastSolvedDate;

    @Column(name = "current_streak", nullable = false)
    private int currentStreak;

    @Column(name = "total_solved", nullable = false)
    private int totalSolved;

    @Column(name = "best_seconds_5")
    private Integer bestSeconds5;

    @Column(name = "best_seconds_7")
    private Integer bestSeconds7;

    @Column(name = "best_seconds_10")
    private Integer bestSeconds10;

    /** 직전에 완성한 판. 같은 완성 요청을 다시 보내도 두 번 세지 않는다. */
    @Column(name = "last_puzzle_id")
    private UUID lastPuzzleId;

    public FencePlayer(Long memberId) {
        this.memberId = memberId;
    }

    public boolean alreadyCounted(UUID puzzleId) {
        return puzzleId.equals(lastPuzzleId);
    }

    /**
     * 완성 기록을 반영한다.
     *
     * @return 이번 판으로 크기별 최고 기록이 새로 생기거나 줄었는지
     */
    public boolean recordSolve(UUID puzzleId, LocalDate today, int size, int seconds, boolean withoutHint) {
        if (lastSolvedDate == null || lastSolvedDate.isBefore(today)) {
            currentStreak = today.minusDays(1).equals(lastSolvedDate) ? currentStreak + 1 : 1;
            lastSolvedDate = today;
        }
        totalSolved++;
        lastPuzzleId = puzzleId;
        if (!withoutHint) return false;
        Integer best = bestSeconds(size);
        if (best != null && best <= seconds) return false;
        switch (size) {
            case 5 -> bestSeconds5 = seconds;
            case 7 -> bestSeconds7 = seconds;
            case 10 -> bestSeconds10 = seconds;
            default -> throw new IllegalArgumentException("지원하지 않는 판 크기: " + size);
        }
        return true;
    }

    /** 어제도 오늘도 완성하지 않았으면 스트릭은 끊긴 것으로 본다. */
    public int streakOn(LocalDate today) {
        if (lastSolvedDate == null || lastSolvedDate.isBefore(today.minusDays(1))) return 0;
        return currentStreak;
    }

    public boolean solvedOn(LocalDate today) {
        return today.equals(lastSolvedDate);
    }

    public Integer bestSeconds(int size) {
        return switch (size) {
            case 5 -> bestSeconds5;
            case 7 -> bestSeconds7;
            case 10 -> bestSeconds10;
            default -> null;
        };
    }
}
