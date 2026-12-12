package com.donggree.place.internal.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 회원이 북마크한 장소. 회원 본인만 본다. */
@Entity
@Table(name = "place_bookmark")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PlaceBookmark {

    @EmbeddedId
    private Key key;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    private PlaceBookmark(Long memberId, Long placeId, LocalDateTime createdAt) {
        if (memberId == null || placeId == null || createdAt == null) {
            throw new IllegalArgumentException("회원·장소·북마크한 시각이 필요합니다");
        }
        this.key = new Key(memberId, placeId);
        this.createdAt = createdAt;
    }

    public static PlaceBookmark of(Long memberId, Long placeId, LocalDateTime now) {
        return new PlaceBookmark(memberId, placeId, now);
    }

    @Embeddable
    @Getter
    @EqualsAndHashCode
    @NoArgsConstructor(access = AccessLevel.PROTECTED)
    public static class Key implements Serializable {

        @Column(name = "member_id")
        private Long memberId;

        @Column(name = "place_id")
        private Long placeId;

        public Key(Long memberId, Long placeId) {
            this.memberId = memberId;
            this.placeId = placeId;
        }
    }
}
