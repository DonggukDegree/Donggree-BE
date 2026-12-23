package com.donggree.campus.internal.infrastructure;

import com.donggree.campus.internal.application.CampusClock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

@Component
public class KoreaCampusClock implements CampusClock {

    private static final ZoneId ZONE = ZoneId.of("Asia/Seoul");

    @Override
    public LocalDateTime now() {
        return LocalDateTime.now(ZONE);
    }
}
