package com.donggree.commute.internal.infrastructure;

import com.donggree.commute.internal.application.CommuteClock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

@Component
public class KoreaCommuteClock implements CommuteClock {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }
}
