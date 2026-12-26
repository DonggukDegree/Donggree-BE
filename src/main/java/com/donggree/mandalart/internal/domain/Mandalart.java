package com.donggree.mandalart.internal.domain;

import com.donggree.global.entity.BaseEntity;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "mandalart_2027")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Mandalart extends BaseEntity {
    @Id
    @Column(name = "member_id")
    private Long memberId;

    @Version
    private Long version;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Plan plan;

    public Mandalart(Long memberId, Plan plan) {
        this.memberId = memberId;
        revise(plan);
    }

    public void revise(Plan plan) {
        this.plan = java.util.Objects.requireNonNull(plan);
    }
}
