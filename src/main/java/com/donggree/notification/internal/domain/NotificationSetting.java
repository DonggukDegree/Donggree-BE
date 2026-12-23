package com.donggree.notification.internal.domain;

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
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 직접 바꾼 수신 설정 한 항목. 바꾼 시각은 마케팅과 야간 수신 동의, 철회 시각을 겸한다. */
@Entity
@Table(name = "notification_setting")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class NotificationSetting {

    @EmbeddedId
    private Key key;

    @Column(name = "is_on", nullable = false)
    private boolean on;

    @Column(name = "changed_at", nullable = false)
    private LocalDateTime changedAt;

    private NotificationSetting(Key key, boolean on, LocalDateTime changedAt) {
        this.key = key;
        this.on = on;
        this.changedAt = changedAt;
    }

    public static NotificationSetting of(Long memberId, NotificationTopic topic, boolean on, LocalDateTime now) {
        return new NotificationSetting(new Key(memberId, topic), on, now);
    }

    /** 값이 실제로 바뀔 때만 시각을 고친다. 같은 값을 다시 보내도 처음 동의한 시각이 남는다. */
    public void change(boolean on, LocalDateTime now) {
        if (this.on == on) return;
        this.on = on;
        this.changedAt = now;
    }

    @Embeddable
    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Key implements Serializable {

        @Column(name = "member_id")
        private Long memberId;

        @Enumerated(EnumType.STRING)
        @Column(name = "topic", length = 20)
        private NotificationTopic topic;

        public Key(Long memberId, NotificationTopic topic) {
            this.memberId = memberId;
            this.topic = topic;
        }
    }
}
