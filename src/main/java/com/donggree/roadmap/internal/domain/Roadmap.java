package com.donggree.roadmap.internal.domain;

import com.donggree.curriculum.StudentTrack;
import com.donggree.global.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

    /** 성적표가 없는 신입생이 고른 학과. 성적표가 있으면 성적표의 학과로 판정하므로 쓰지 않는다. */
    @Column(name = "department_id")
    private Long departmentId;

    /** 신입생이 학과와 함께 고른 과정. 심화과정과 일반과정을 나누지 않는 학과면 null이다. */
    @Enumerated(EnumType.STRING)
    @Column(name = "department_track", length = 10)
    private StudentTrack departmentTrack;

    /** 졸업 요건이 달라지므로 담은 과목과 학기 설정을 모두 비운다. 학과와 과정이 모두 같으면 그대로 둔다. */
    public void changeDepartment(Long departmentId, StudentTrack track) {
        if (departmentId == null) throw new IllegalArgumentException("학과가 필요합니다");
        if (departmentId.equals(this.departmentId) && track == this.departmentTrack) return;
        this.departmentId = departmentId;
        this.departmentTrack = track;
        this.plan = RoadmapPlan.empty();
    }

    public void replacePlan(RoadmapPlan plan) {
        if (plan == null) throw new IllegalArgumentException("수강 계획이 필요합니다");
        this.plan = plan;
    }
}
