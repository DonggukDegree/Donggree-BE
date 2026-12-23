package com.donggree.commute.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 알려준 에스컬레이터 상태. 회원마다 한 곳에 가장 최근 제보 하나만 두어 여러 번 눌러도 한 명으로 센다. */
@Entity
@Table(name = "escalator_report")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class EscalatorReport {

    @EmbeddedId
    private Key key;

    @Column(name = "is_stopped", nullable = false)
    private boolean stopped;

    @Column(name = "reported_at", nullable = false)
    private LocalDateTime reportedAt;

    public static EscalatorReport of(Long memberId, Escalator escalator, boolean stopped, LocalDateTime at) {
        EscalatorReport report = new EscalatorReport();
        report.key = new Key(memberId, escalator);
        report.stopped = stopped;
        report.reportedAt = at;
        return report;
    }

    @Embeddable
    @Getter
    @EqualsAndHashCode
    @AllArgsConstructor
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Key implements Serializable {

        @Column(name = "member_id", nullable = false)
        private Long memberId;

        @Enumerated(EnumType.STRING)
        @Column(name = "escalator", nullable = false, length = 20)
        private Escalator escalator;
    }
}
