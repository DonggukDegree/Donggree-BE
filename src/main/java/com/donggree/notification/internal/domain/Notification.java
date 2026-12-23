package com.donggree.notification.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 받은 알림 한 건. {@link NotificationRepository#insert}의 중복 무시 INSERT로만 만든다. */
@Entity
@Table(name = "notification")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "member_id", nullable = false)
    private Long memberId;

    @Enumerated(EnumType.STRING)
    @Column(name = "topic", nullable = false, length = 20)
    private NotificationTopic topic;

    @Column(name = "title", nullable = false, length = NotificationMessage.TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "link", nullable = false, length = NotificationMessage.LINK_MAX_LENGTH)
    private String link;

    @Column(name = "dedup_key", nullable = false, length = NotificationMessage.KEY_MAX_LENGTH)
    private String dedupKey;

    @Column(name = "read_at")
    private LocalDateTime readAt;

    /** 회원이 목록에서 지운 시각. */
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
