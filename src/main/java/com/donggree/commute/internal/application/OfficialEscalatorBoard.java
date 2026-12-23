package com.donggree.commute.internal.application;

import com.donggree.commute.internal.domain.Escalator;
import com.donggree.commute.internal.domain.EscalatorStatus.OfficialStatus;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 마지막으로 받은 공식 상태를 메모리에 둔다. 다시 켜면 곧바로 새로 받으므로 DB에 저장하지 않는다. */
@Component
@RequiredArgsConstructor
public class OfficialEscalatorBoard {

    /** 조회가 계속 실패하면 오래된 상태를 지금 상태처럼 보여주지 않는다. */
    private static final Duration MAX_AGE = Duration.ofHours(2);

    private final OfficialEscalatorClient client;
    private final CommuteClock clock;

    private volatile Map<Escalator, OfficialStatus> statuses = Map.of();

    public void refresh() {
        client.fetchStopped().ifPresent(stopped -> {
            LocalDateTime now = clock.now();
            Map<Escalator, OfficialStatus> next = new EnumMap<>(Escalator.class);
            stopped.forEach((escalator, isStopped) -> next.put(escalator, new OfficialStatus(isStopped, now)));
            statuses = Map.copyOf(next);
        });
    }

    /** @return 공식 상태. 없거나 너무 오래됐으면 null */
    public OfficialStatus find(Escalator escalator) {
        OfficialStatus status = statuses.get(escalator);
        return status == null || status.fetchedAt().isBefore(clock.now().minus(MAX_AGE)) ? null : status;
    }
}
