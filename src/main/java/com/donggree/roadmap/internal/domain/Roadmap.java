package com.donggree.roadmap.internal.domain;

import com.donggree.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 회원의 수강 로드맵. 회원마다 하나이며 졸업 판정과 성적표에는 영향을 주지 않는다. */
@Entity
@Table(name = "roadmap")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Roadmap extends BaseEntity {

    @Id
    @Column(name = "member_id")
    private Long memberId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "plan", nullable = false, columnDefinition = "jsonb")
    private RoadmapPlan plan;

    public void replacePlan(RoadmapPlan plan) {
        if (plan == null) throw new IllegalArgumentException("수강 계획이 필요합니다");
        this.plan = plan;
    }
}
