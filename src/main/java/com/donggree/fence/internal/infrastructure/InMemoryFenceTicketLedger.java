package com.donggree.fence.internal.infrastructure;

import com.donggree.fence.internal.application.FenceClock;
import com.donggree.fence.internal.application.FenceTicketLedger;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 판별 힌트 수·완성 여부를 메모리에만 둔다. 토큰 유효기간이 지난 기록은 쓰기 때마다 주기적으로 지운다.
 *
 * <p>서버를 다시 띄우면 비워지지만, 완성 중복은 회원 통계의 직전 판 ID와 하루 1회 적립 제약이 한 번 더 막는다.
 * 인스턴스가 여러 대가 되면 공유 저장소로 바꿔야 한다.
 */
@Component
@RequiredArgsConstructor
public class InMemoryFenceTicketLedger implements FenceTicketLedger {
    private static final long SWEEP_INTERVAL_MILLIS = 10 * 60 * 1000L;

    private final FenceClock clock;
    private final Map<UUID, Entry> entries = new ConcurrentHashMap<>();
    private volatile long lastSweep;

    private static final class Entry {
        final Instant expiresAt;
        int hints;
        boolean completed;

        Entry(Instant expiresAt) {
            this.expiresAt = expiresAt;
        }
    }

    @Override
    public int useHint(UUID puzzleId, int max, Instant expiresAt) {
        sweepIfDue();
        var entry = entries.computeIfAbsent(puzzleId, id -> new Entry(expiresAt));
        synchronized (entry) {
            if (entry.hints >= max) return -1;
            return ++entry.hints;
        }
    }

    @Override
    public int hintsUsed(UUID puzzleId) {
        var entry = entries.get(puzzleId);
        if (entry == null) return 0;
        synchronized (entry) {
            return entry.hints;
        }
    }

    @Override
    public boolean completed(UUID puzzleId) {
        var entry = entries.get(puzzleId);
        if (entry == null) return false;
        synchronized (entry) {
            return entry.completed;
        }
    }

    @Override
    public void markCompleted(UUID puzzleId, Instant expiresAt) {
        sweepIfDue();
        var entry = entries.computeIfAbsent(puzzleId, id -> new Entry(expiresAt));
        synchronized (entry) {
            entry.completed = true;
        }
    }

    private void sweepIfDue() {
        var now = clock.now();
        if (now.toEpochMilli() - lastSweep < SWEEP_INTERVAL_MILLIS) return;
        lastSweep = now.toEpochMilli();
        entries.values().removeIf(entry -> entry.expiresAt.isBefore(now));
    }
}
