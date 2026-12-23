package com.donggree.roadmap.internal.domain;

import com.donggree.curriculum.StudentTrack;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RoadmapRepository extends JpaRepository<Roadmap, Long> {

    /** 두 화면에서 동시에 처음 저장해도 충돌하지 않도록 빈 계획을 먼저 만든다. 이미 있으면 그대로 둔다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(
            value = "INSERT INTO roadmap (member_id, plan, created_at, updated_at) "
                    + "VALUES (:memberId, '{\"semesters\":[],\"courses\":[],\"checkedKeys\":[]}', now(), now()) "
                    + "ON CONFLICT DO NOTHING",
            nativeQuery = true)
    void createIfAbsent(@Param("memberId") Long memberId);

    /** 신입생 때 고른 학과와 과정이 성적표와 같으면 계획을 그대로 둔다. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Roadmap r where r.memberId = :memberId"
            + " and (r.departmentId is null or :departmentId is null or r.departmentId <> :departmentId"
            + " or (r.departmentTrack is not null and r.departmentTrack <> :track))")
    int deleteByMemberUnlessDepartment(
            @Param("memberId") Long memberId,
            @Param("departmentId") Long departmentId,
            @Param("track") StudentTrack track);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Roadmap r where r.memberId = :memberId")
    int deleteByMember(@Param("memberId") Long memberId);
}
