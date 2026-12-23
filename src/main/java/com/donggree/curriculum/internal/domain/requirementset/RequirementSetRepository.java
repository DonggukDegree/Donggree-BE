package com.donggree.curriculum.internal.domain.requirementset;

import com.donggree.curriculum.internal.domain.enums.RequirementTrack;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RequirementSetRepository extends JpaRepository<RequirementSet, Long> {

    List<RequirementSet> findByDepartmentIdAndActiveTrue(Long departmentId);

    List<RequirementSet> findByDepartmentIdInAndActiveTrue(Collection<Long> departmentIds);

    List<RequirementSet> findByActiveTrueAndYearStartLessThanEqualAndYearEndGreaterThanEqual(
            int admissionYear, int sameAdmissionYear);

    /**
     * 같은 (학과, 적용년도 범위, 과정) lineage의 최신 버전 세트를 조회한다. 생성/수정 시 다음 버전 자동 채번에 사용한다.
     * 없으면 첫 버전(1)을 부여한다. 과정이 다르면 별도 lineage라 버전도 각각 1부터 매겨진다.
     */
    Optional<RequirementSet> findTopByDepartmentIdAndYearStartAndYearEndAndTrackOrderByVersionDesc(
            Long departmentId, int yearStart, int yearEnd, RequirementTrack track);

    /**
     * 같은 학과에 적용년도 범위가 겹치면서 적용 대상 학생까지 겹치는 활성 세트가 있는지 DB에서 직접 판별한다(생성 검증용).
     * 범위 겹침 조건(yearStart ≤ 신규 yearEnd AND yearEnd ≥ 신규 yearStart)을 파생 쿼리로 표현했다.
     * tracks에는 {@link RequirementTrack#conflictingTracks()}를 넘긴다 — 일반과정과 심화과정 세트는
     * 서로 다른 학생을 보므로 적용년도가 겹쳐도 공존할 수 있고, 그 조합만 검사에서 빠진다.
     */
    boolean existsByActiveTrueAndDepartmentIdAndTrackInAndYearStartLessThanEqualAndYearEndGreaterThanEqual(
            Long departmentId, Collection<RequirementTrack> tracks, int yearEnd, int yearStart);

    /** 위와 동일하되 자기 자신(id)은 제외한다(수정 검증용). */
    boolean existsByActiveTrueAndDepartmentIdAndTrackInAndYearStartLessThanEqualAndYearEndGreaterThanEqualAndIdNot(
            Long departmentId, Collection<RequirementTrack> tracks, int yearEnd, int yearStart, Long id);
}
