package com.donggree.roadmap.internal.application.readmodel;

import com.donggree.curriculum.StudentTrack;
import com.donggree.graduation.PlannedGraduationView;
import com.donggree.roadmap.internal.domain.RoadmapPlan;

/**
 * 저장된 계획과 그 계획을 반영한 졸업 요건 판정 결과.
 *
 * @param completedSemesters 성적표의 등록 정규학기 수
 * @param freshman 성적표가 없는 신입생이 고른 학과와 과정. 성적표로 판정했으면 null
 */
public record RoadmapReadModel(
        RoadmapPlan plan, PlannedGraduationView graduation, int completedSemesters, Freshman freshman) {

    public record Freshman(
            int admissionYear, Long departmentId, String collegeName, String departmentName, StudentTrack track) {}
}
