package com.donggree.fence.internal.infrastructure;

import com.donggree.fence.internal.application.FenceClock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

/** 스트릭·적립 날짜는 클라이언트 시계와 무관하게 한국 표준시로 정한다. */
@Component
public class SystemFenceClock implements FenceClock {
    static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Override
    public Instant now() {
        return Instant.now();
    }

    @Override
    public LocalDate today() {
        return now().atZone(ZONE).toLocalDate();
    }
}
